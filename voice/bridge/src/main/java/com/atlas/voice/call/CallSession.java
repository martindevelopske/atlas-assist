package com.atlas.voice.call;

import com.atlas.voice.agent.VoiceAgent;
import com.atlas.voice.agent.VoiceAgentFactory;
import com.atlas.voice.agent.VoiceAgentListener;
import com.atlas.voice.atlas.AtlasApi;
import com.atlas.voice.audio.Downsampler;
import com.atlas.voice.audio.OutboundAudio;
import com.atlas.voice.audio.Upsampler;
import com.atlas.voice.audiosocket.AudioSocketCodec;
import com.atlas.voice.audiosocket.Frame;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.Socket;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One phone call: reads caller audio from Asterisk, streams it to the voice model, plays the model's speech
 * back in real time, and runs its tool calls through {@link CallTools}.
 */
public final class CallSession implements VoiceAgentListener, Runnable {

    private static final Logger log = LoggerFactory.getLogger(CallSession.class);

    static final String GREETING_INSTRUCTION =
            "A caller has just connected. Greet them as the Atlas Assist payment line and ask for their account number.";
    static final String TIME_UP_INSTRUCTION =
            "The call has reached its time limit. Tell the caller politely, say goodbye, then call end_call.";

    private final Socket socket;
    private final VoiceAgentFactory agentFactory;
    private final CallTools tools;
    private final CallSettings settings;
    private final byte[] fallbackAudio;

    /** Caller audio is sent to the model in 100 ms chunks (16 kHz, 16-bit) rather than every 20 ms frame. */
    static final int CALLER_CHUNK_BYTES = 3200;

    private final Upsampler upsampler = new Upsampler();
    private final java.io.ByteArrayOutputStream callerChunk = new java.io.ByteArrayOutputStream();
    private final Downsampler downsampler = new Downsampler(3);
    private final OutboundAudio outbound = new OutboundAudio();
    private final ScheduledExecutorService timers = Executors.newScheduledThreadPool(1, Thread.ofVirtual().factory());
    private final AtomicBoolean ended = new AtomicBoolean();

    private volatile VoiceAgent agent;
    private volatile OutputStream out;
    private volatile boolean agentTurnComplete = true;
    private volatile boolean hangupRequested;
    private volatile String callId = "unknown";

    public CallSession(Socket socket, VoiceAgentFactory agentFactory, AtlasApi atlas, CallSettings settings,
                       byte[] fallbackAudio) {
        this.socket = socket;
        this.agentFactory = agentFactory;
        this.tools = new CallTools(atlas, settings.maxInvalidAttempts());
        this.settings = settings;
        this.fallbackAudio = fallbackAudio;
    }

    @Override
    public void run() {
        try (socket) {
            out = socket.getOutputStream();
            DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            Frame first = AudioSocketCodec.read(in);
            if (first == null || first.type() != com.atlas.voice.audiosocket.FrameType.UUID) {
                log.warn("Connection did not start with a call id; closing");
                return;
            }
            UUID id = first.asUuid();
            callId = id.toString().substring(0, 8);
            MDC.put("call", callId);
            log.info("Call started");

            timers.scheduleAtFixedRate(this::playNextFrame, 0, 20, TimeUnit.MILLISECONDS);
            startAgent();
            timers.schedule(this::timeUp, settings.maxCallDuration().toMillis(), TimeUnit.MILLISECONDS);

            readCallerAudio(in);
        } catch (IOException e) {
            if (!ended.get()) {
                log.info("Call connection closed: {}", e.getMessage());
            }
        } finally {
            finish();
            log.info("Call ended");
            MDC.remove("call");
        }
    }

    private void startAgent() {
        try {
            agent = agentFactory.connect(this);
            agent.sendInstruction(GREETING_INSTRUCTION);
        } catch (Exception e) {
            log.error("Could not start the voice model session: {}", e.toString());
            playFallbackThenHangUp();
        }
    }

    private void readCallerAudio(DataInputStream in) throws IOException {
        Frame frame;
        while (!ended.get() && (frame = AudioSocketCodec.read(in)) != null) {
            switch (frame.type()) {
                case AUDIO -> {
                    VoiceAgent current = agent;
                    if (current != null && !hangupRequested) {
                        callerChunk.writeBytes(upsampler.process(frame.payload()));
                        if (callerChunk.size() >= CALLER_CHUNK_BYTES) {
                            current.sendAudio(callerChunk.toByteArray());
                            callerChunk.reset();
                        }
                    }
                }
                case HANGUP -> {
                    log.info("Caller hung up");
                    return;
                }
                case ERROR -> {
                    log.warn("Asterisk reported an AudioSocket error");
                    return;
                }
                default -> {
                    // DTMF and repeated ids are not used by this agent.
                }
            }
        }
    }

    /** Runs every 20 ms: sends one frame of model speech, or hangs up once a requested goodbye has played. */
    private void playNextFrame() {
        if (ended.get()) {
            return;
        }
        try {
            byte[] frame = outbound.nextFrame();
            if (frame == null && agentTurnComplete) {
                frame = outbound.flushFrame();
            }
            if (frame != null) {
                write(Frame.audio(frame));
            } else if (hangupRequested && agentTurnComplete && outbound.isEmpty()) {
                hangUp();
            }
        } catch (IOException e) {
            ended.set(true);
        } catch (RuntimeException e) {
            log.warn("Audio pacing error: {}", e.toString());
        }
    }

    private void timeUp() {
        log.info("Call time limit reached");
        VoiceAgent current = agent;
        if (current != null) {
            current.sendInstruction(TIME_UP_INSTRUCTION);
        }
        timers.schedule(this::hangUp, settings.hangupGrace().toMillis(), TimeUnit.MILLISECONDS);
    }

    private void playFallbackThenHangUp() {
        outbound.clear();
        outbound.add(fallbackAudio);
        agentTurnComplete = true;
        requestHangup();
    }

    private void requestHangup() {
        hangupRequested = true;
        // Safety net in case the model never finishes its last turn.
        timers.schedule(this::hangUp, settings.hangupGrace().toMillis(), TimeUnit.MILLISECONDS);
    }

    private void hangUp() {
        if (ended.compareAndSet(false, true)) {
            try {
                write(Frame.hangup());
            } catch (IOException ignored) {
                // The caller may already be gone.
            }
            closeQuietly();
        }
    }

    private void finish() {
        ended.set(true);
        timers.shutdownNow();
        VoiceAgent current = agent;
        if (current != null) {
            current.close();
        }
        closeQuietly();
    }

    private synchronized void write(Frame frame) throws IOException {
        AudioSocketCodec.write(out, frame);
    }

    private void closeQuietly() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // nothing to do
        }
    }

    // --- events from the voice model ---

    @Override
    public void onAudio(byte[] pcm24k) {
        agentTurnComplete = false;
        outbound.add(downsampler.process(pcm24k));
    }

    @Override
    public void onInterrupted() {
        outbound.clear();
        downsampler.reset();
    }

    @Override
    public void onToolCall(String toolCallId, String name, JsonNode args) {
        Thread.ofVirtual().start(() -> {
            MDC.put("call", callId);
            log.info("Tool call: {}", name);
            ToolResult result = tools.handle(name, args);
            VoiceAgent current = agent;
            if (current != null) {
                current.sendToolResult(toolCallId, name, result.response());
            }
            if (result.endCall()) {
                requestHangup();
            }
        });
    }

    @Override
    public void onCallerTranscript(String text) {
        tools.callerSaid(text);
        log.debug("Caller: {}", text);
    }

    @Override
    public void onAgentTranscript(String text) {
        tools.agentSpoke();
        log.debug("Agent: {}", text);
    }

    @Override
    public void onTurnComplete() {
        agentTurnComplete = true;
    }

    @Override
    public void onClosed(String reason, boolean error) {
        // While still connecting, startAgent() handles the failure; afterwards it is a mid-call failure.
        if (ended.get() || hangupRequested || agent == null) {
            return;
        }
        MDC.put("call", callId);
        if (error) {
            log.error("Voice model session failed mid-call: {}", reason);
        } else {
            log.info("Voice model session closed: {}", reason);
        }
        playFallbackThenHangUp();
    }
}
