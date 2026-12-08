package com.atlas.voice;

import com.atlas.voice.agent.GeminiLiveAgent;
import com.atlas.voice.agent.VoiceAgentFactory;
import com.atlas.voice.atlas.AtlasApi;
import com.atlas.voice.atlas.AtlasHttpClient;
import com.atlas.voice.audiosocket.AudioSocketServer;
import com.atlas.voice.call.CallSession;
import com.atlas.voice.call.CallSettings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class VoiceBridgeApplication {

    private static final Logger log = LoggerFactory.getLogger(VoiceBridgeApplication.class);

    private VoiceBridgeApplication() {
    }

    public static void main(String[] args) throws IOException {
        BridgeConfig config = BridgeConfig.fromEnv(System.getenv());
        log.info("Starting voice bridge: {}", config);

        VoiceAgentFactory agents = GeminiLiveAgent.factory(new GeminiLiveAgent.Settings(
                config.geminiApiKey(), config.geminiModel(), config.geminiVoice(), config.geminiEndpoint(),
                resourceText("/system-prompt.txt")));
        AtlasApi atlas = new AtlasHttpClient(config.atlasBaseUrl(), config.tenantToken());
        CallSettings settings = new CallSettings(config.maxCallDuration(), config.maxInvalidAttempts(), Duration.ofSeconds(15));
        byte[] fallback = resourceBytes("/fallback-8k.pcm");

        try (AudioSocketServer server = new AudioSocketServer(config.port(),
                socket -> new CallSession(socket, agents, atlas, settings, fallback))) {
            server.serve();
        }
    }

    static String resourceText(String path) throws IOException {
        return new String(resourceBytes(path), StandardCharsets.UTF_8);
    }

    static byte[] resourceBytes(String path) throws IOException {
        try (InputStream in = VoiceBridgeApplication.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IOException("Missing resource " + path);
            }
            return in.readAllBytes();
        }
    }
}
