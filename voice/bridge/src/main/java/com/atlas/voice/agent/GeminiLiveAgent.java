package com.atlas.voice.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * A Gemini Live API session over WebSocket (BidiGenerateContent): caller audio goes up as realtime input,
 * model speech, transcripts and tool calls come back as server messages.
 *
 * <p>Java's WebSocket allows one outstanding send, and a send that never completes blocks every later one.
 * So all sends go through one sender thread and a queue: stale caller audio is dropped if the network falls
 * behind, and a send stuck for {@link #SEND_TIMEOUT} ends the session so the call can fail over gracefully.
 */
public final class GeminiLiveAgent implements VoiceAgent {

    private static final Logger log = LoggerFactory.getLogger(GeminiLiveAgent.class);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Duration SETUP_TIMEOUT = Duration.ofSeconds(10);
    static final Duration SEND_TIMEOUT = Duration.ofSeconds(10);
    /** About 2 s of caller audio at 100 ms per message; older audio is useless to a live conversation. */
    private static final int MAX_QUEUED_AUDIO = 20;

    private record Outgoing(String json, boolean audio) {
    }

    private final WebSocket socket;
    private final VoiceAgentListener listener;
    private final BlockingQueue<Outgoing> outgoing = new LinkedBlockingQueue<>();
    private final Thread sender;
    private volatile boolean closing;
    private volatile boolean failed;
    private int droppedAudio;

    private GeminiLiveAgent(WebSocket socket, VoiceAgentListener listener) {
        this.socket = socket;
        this.listener = listener;
        this.sender = Thread.ofVirtual().name("gemini-sender").start(this::sendLoop);
    }

    public record Settings(String apiKey, String model, String voice, String endpoint, String systemPrompt) {
    }

    public static VoiceAgentFactory factory(Settings settings) {
        return listener -> connect(settings, listener);
    }

    static GeminiLiveAgent connect(Settings settings, VoiceAgentListener listener) throws Exception {
        CompletableFuture<Void> ready = new CompletableFuture<>();
        Receiver receiver = new Receiver(listener, ready);
        WebSocket socket = HttpClient.newHttpClient().newWebSocketBuilder()
                .header("x-goog-api-key", settings.apiKey())
                .connectTimeout(SETUP_TIMEOUT)
                .buildAsync(URI.create(settings.endpoint()), receiver)
                .get(SETUP_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        GeminiLiveAgent agent = new GeminiLiveAgent(socket, listener);
        receiver.agent = agent;
        agent.enqueue(setupMessage(settings), false);
        try {
            ready.get(SETUP_TIMEOUT.toSeconds(), TimeUnit.SECONDS);
        } catch (Exception e) {
            agent.close();
            throw e;
        }
        return agent;
    }

    static Map<String, Object> setupMessage(Settings settings) {
        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("responseModalities", List.of("AUDIO"));
        if (settings.voice() != null && !settings.voice().isBlank()) {
            generationConfig.put("speechConfig", Map.of(
                    "voiceConfig", Map.of("prebuiltVoiceConfig", Map.of("voiceName", settings.voice()))));
        }
        Map<String, Object> setup = new LinkedHashMap<>();
        setup.put("model", "models/" + settings.model());
        setup.put("generationConfig", generationConfig);
        setup.put("systemInstruction", Map.of("parts", List.of(Map.of("text", settings.systemPrompt()))));
        setup.put("tools", List.of(Map.of("functionDeclarations", AgentTools.declarations())));
        setup.put("inputAudioTranscription", Map.of());
        setup.put("outputAudioTranscription", Map.of());
        return Map.of("setup", setup);
    }

    @Override
    public void sendAudio(byte[] pcm16k) {
        enqueue(Map.of("realtimeInput", Map.of("audio", Map.of(
                "data", Base64.getEncoder().encodeToString(pcm16k),
                "mimeType", "audio/pcm;rate=16000"))), true);
    }

    @Override
    public void sendInstruction(String text) {
        enqueue(Map.of("realtimeInput", Map.of("text", text)), false);
    }

    @Override
    public void sendToolResult(String callId, String name, Map<String, Object> result) {
        enqueue(Map.of("toolResponse", Map.of("functionResponses", List.of(Map.of(
                "id", callId, "name", name, "response", result)))), false);
    }

    @Override
    public void close() {
        if (closing) {
            return;
        }
        closing = true;
        sender.interrupt();
        socket.abort();
    }

    private void enqueue(Map<String, Object> message, boolean audio) {
        if (closing || failed) {
            return;
        }
        if (audio && outgoing.size() >= MAX_QUEUED_AUDIO) {
            if (droppedAudio++ % 50 == 0) {
                log.warn("Network to the voice model is falling behind; dropping caller audio");
            }
            return;
        }
        try {
            outgoing.add(new Outgoing(JSON.writeValueAsString(message), audio));
        } catch (Exception e) {
            log.warn("Could not encode a message for the voice model: {}", e.toString());
        }
    }

    private void sendLoop() {
        try {
            while (!closing) {
                Outgoing message = outgoing.take();
                socket.sendText(message.json(), true).get(SEND_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (TimeoutException e) {
            fail("a send to the voice model was stuck for " + SEND_TIMEOUT.toSeconds() + " s");
        } catch (Exception e) {
            fail("sending to the voice model failed: " + e);
        }
    }

    private void fail(String reason) {
        if (closing || failed) {
            return;
        }
        failed = true;
        log.error("Voice model session failed: {}", reason);
        socket.abort();
        listener.onClosed(reason, true);
    }

    private static final class Receiver implements WebSocket.Listener {

        private final VoiceAgentListener listener;
        private final CompletableFuture<Void> ready;
        private final StringBuilder text = new StringBuilder();
        private final ByteArrayOutputStream binary = new ByteArrayOutputStream();
        private volatile GeminiLiveAgent agent;

        Receiver(VoiceAgentListener listener, CompletableFuture<Void> ready) {
            this.listener = listener;
            this.ready = ready;
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            text.append(data);
            if (last) {
                String message = text.toString();
                text.setLength(0);
                handle(message);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onBinary(WebSocket webSocket, ByteBuffer data, boolean last) {
            byte[] chunk = new byte[data.remaining()];
            data.get(chunk);
            binary.writeBytes(chunk);
            if (last) {
                String message = binary.toString(StandardCharsets.UTF_8);
                binary.reset();
                handle(message);
            }
            webSocket.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            boolean expected = agent != null && agent.closing;
            ready.completeExceptionally(new IllegalStateException("Closed during setup: " + statusCode + " " + reason));
            listener.onClosed(statusCode + " " + reason, !expected);
            return null;
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            ready.completeExceptionally(error);
            listener.onClosed(error.toString(), true);
        }

        private void handle(String raw) {
            JsonNode message;
            try {
                message = JSON.readTree(raw);
            } catch (Exception e) {
                log.warn("Unreadable message from the voice model");
                return;
            }
            if (message.has("setupComplete")) {
                ready.complete(null);
                return;
            }
            JsonNode toolCall = message.get("toolCall");
            if (toolCall != null) {
                for (JsonNode call : toolCall.path("functionCalls")) {
                    listener.onToolCall(call.path("id").asText(), call.path("name").asText(), call.path("args"));
                }
                return;
            }
            JsonNode content = message.get("serverContent");
            if (content != null) {
                handleContent(content);
                return;
            }
            if (message.has("goAway")) {
                log.warn("Voice model will end the session soon: {}", message.get("goAway"));
            }
        }

        private void handleContent(JsonNode content) {
            if (content.path("interrupted").asBoolean(false)) {
                listener.onInterrupted();
            }
            for (JsonNode part : content.path("modelTurn").path("parts")) {
                JsonNode inline = part.get("inlineData");
                if (inline != null && inline.path("mimeType").asText().startsWith("audio/pcm")) {
                    listener.onAudio(Base64.getDecoder().decode(inline.path("data").asText()));
                }
            }
            String heard = content.path("inputTranscription").path("text").asText("");
            if (!heard.isEmpty()) {
                listener.onCallerTranscript(heard);
            }
            String said = content.path("outputTranscription").path("text").asText("");
            if (!said.isEmpty()) {
                listener.onAgentTranscript(said);
            }
            if (content.path("turnComplete").asBoolean(false)) {
                listener.onTurnComplete();
            }
        }
    }
}
