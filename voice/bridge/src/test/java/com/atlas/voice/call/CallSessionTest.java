package com.atlas.voice.call;

import com.atlas.voice.agent.VoiceAgent;
import com.atlas.voice.agent.VoiceAgentFactory;
import com.atlas.voice.agent.VoiceAgentListener;
import com.atlas.voice.audiosocket.AudioSocketCodec;
import com.atlas.voice.audiosocket.Frame;
import com.atlas.voice.audiosocket.FrameType;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/** Drives a CallSession over a real socket, with the test playing Asterisk and a fake voice model. */
class CallSessionTest {

    private static final byte[] FALLBACK = new byte[960];
    private static final CallSettings SETTINGS = new CallSettings(Duration.ofMinutes(1), 3, Duration.ofSeconds(2));

    private ServerSocket server;
    private Socket asterisk;
    private OutputStream toBridge;
    private DataInputStream fromBridge;

    @BeforeEach
    void setUp() throws IOException {
        server = new ServerSocket(0);
    }

    @AfterEach
    void tearDown() throws IOException {
        if (asterisk != null) {
            asterisk.close();
        }
        server.close();
    }

    private void startCall(VoiceAgentFactory factory) throws IOException {
        asterisk = new Socket("localhost", server.getLocalPort());
        asterisk.setSoTimeout(5000);
        Socket bridgeSide = server.accept();
        Thread.ofVirtual().start(new CallSession(bridgeSide, factory, new FakeAtlas(), SETTINGS, FALLBACK));
        toBridge = asterisk.getOutputStream();
        fromBridge = new DataInputStream(asterisk.getInputStream());
        AudioSocketCodec.write(toBridge, Frame.uuid(UUID.randomUUID()));
    }

    /** Reads frames until the bridge hangs up; returns how many audio bytes were played. */
    private int audioBytesUntilHangup() throws IOException {
        int audio = 0;
        Frame frame;
        while ((frame = AudioSocketCodec.read(fromBridge)) != null) {
            if (frame.type() == FrameType.HANGUP) {
                return audio;
            }
            if (frame.type() == FrameType.AUDIO) {
                assertThat(frame.payload()).hasSize(320);
                audio += frame.payload().length;
            }
        }
        throw new AssertionError("connection closed without a hangup frame");
    }

    @Test
    void greetsRelaysAudioBothWaysAndHangsUpAfterGoodbye() throws Exception {
        FakeAgent agent = new FakeAgent();
        startCall(agent.factory());
        assertThat(agent.connected.await(2, TimeUnit.SECONDS)).isTrue();

        for (int i = 0; i < 5; i++) {                     // 100 ms of caller audio
            AudioSocketCodec.write(toBridge, Frame.audio(new byte[320]));
        }
        agent.awaitAudioBytes(CallSession.CALLER_CHUNK_BYTES);
        assertThat(agent.instructions).containsExactly(CallSession.GREETING_INSTRUCTION);

        agent.listener.onAudio(new byte[4800]);          // 100 ms of 24 kHz speech
        agent.listener.onTurnComplete();
        agent.listener.onToolCall("t1", "end_call", JsonNodeFactory.instance.objectNode());

        assertThat(audioBytesUntilHangup()).isEqualTo(1600); // 100 ms at 8 kHz
        assertThat(agent.toolResults).containsExactly("end_call");
    }

    @Test
    void playsTheFallbackMessageWhenTheModelCannotBeReached() throws Exception {
        startCall(listener -> {
            throw new IOException("no network");
        });

        assertThat(audioBytesUntilHangup()).isEqualTo(FALLBACK.length);
    }

    @Test
    void playsTheFallbackMessageWhenTheModelDropsMidCall() throws Exception {
        FakeAgent agent = new FakeAgent();
        startCall(agent.factory());
        assertThat(agent.connected.await(2, TimeUnit.SECONDS)).isTrue();

        agent.listener.onAudio(new byte[48000]);          // a long sentence is playing...
        agent.listener.onClosed("1011 internal error", true);

        // ...and is replaced by the fallback (the 20 ms pacer may already have played a frame or two of it)
        assertThat(audioBytesUntilHangup()).isBetween(FALLBACK.length, FALLBACK.length + 640);
    }

    @Test
    void bargeInStopsQueuedSpeech() throws Exception {
        FakeAgent agent = new FakeAgent();
        startCall(agent.factory());
        assertThat(agent.connected.await(2, TimeUnit.SECONDS)).isTrue();

        agent.listener.onAudio(new byte[48000 * 5]);      // 5 s of speech queued
        agent.listener.onInterrupted();                   // caller talks over it
        agent.listener.onTurnComplete();
        agent.listener.onToolCall("t1", "end_call", JsonNodeFactory.instance.objectNode());

        assertThat(audioBytesUntilHangup()).isLessThan(16000); // far less than the 5 s (80 000 bytes) queued
    }

    @Test
    void callerHangupClosesTheModelSession() throws Exception {
        FakeAgent agent = new FakeAgent();
        startCall(agent.factory());
        assertThat(agent.connected.await(2, TimeUnit.SECONDS)).isTrue();

        AudioSocketCodec.write(toBridge, Frame.hangup());

        assertThat(agent.closed.await(2, TimeUnit.SECONDS)).isTrue();
    }

    private static final class FakeAgent implements VoiceAgent {

        final CountDownLatch connected = new CountDownLatch(1);
        final CountDownLatch closed = new CountDownLatch(1);
        final List<String> instructions = new CopyOnWriteArrayList<>();
        final List<String> toolResults = new CopyOnWriteArrayList<>();
        final AtomicInteger audioBytes = new AtomicInteger();
        volatile VoiceAgentListener listener;

        VoiceAgentFactory factory() {
            return l -> {
                listener = l;
                connected.countDown();
                return this;
            };
        }

        void awaitAudioBytes(int expected) throws InterruptedException {
            long deadline = System.currentTimeMillis() + 2000;
            while (audioBytes.get() < expected && System.currentTimeMillis() < deadline) {
                Thread.sleep(10);
            }
            assertThat(audioBytes.get()).isEqualTo(expected);
        }

        @Override
        public void sendAudio(byte[] pcm16k) {
            audioBytes.addAndGet(pcm16k.length);
        }

        @Override
        public void sendInstruction(String text) {
            instructions.add(text);
        }

        @Override
        public void sendToolResult(String callId, String name, Map<String, Object> result) {
            toolResults.add(name);
        }

        @Override
        public void close() {
            closed.countDown();
        }
    }
}
