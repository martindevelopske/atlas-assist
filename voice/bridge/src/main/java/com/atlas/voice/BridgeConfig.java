package com.atlas.voice;

import java.time.Duration;
import java.util.Map;

/** Settings read from environment variables. Secrets (the API key, the tenant token) only ever come from here. */
public record BridgeConfig(
        int port,
        String geminiApiKey,
        String geminiModel,
        String geminiVoice,
        String geminiEndpoint,
        String atlasBaseUrl,
        String tenantToken,
        Duration maxCallDuration,
        int maxInvalidAttempts) {

    static final String DEFAULT_ENDPOINT =
            "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent";

    public static BridgeConfig fromEnv(Map<String, String> env) {
        return new BridgeConfig(
                Integer.parseInt(env.getOrDefault("VOICE_BRIDGE_PORT", "9092")),
                required(env, "GEMINI_API_KEY"),
                env.getOrDefault("GEMINI_MODEL", "gemini-3.8-live"),
                env.getOrDefault("GEMINI_VOICE", ""),
                env.getOrDefault("GEMINI_LIVE_ENDPOINT", DEFAULT_ENDPOINT),
                env.getOrDefault("ATLAS_BASE_URL", "http://app:8080"),
                required(env, "VOICE_TENANT_TOKEN"),
                Duration.parse(env.getOrDefault("VOICE_MAX_CALL_DURATION", "PT5M")),
                Integer.parseInt(env.getOrDefault("VOICE_MAX_INVALID_ATTEMPTS", "3")));
    }

    private static String required(Map<String, String> env, String name) {
        String value = env.get(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(name + " must be set (see .env.example)");
        }
        return value;
    }

    @Override
    public String toString() {
        return "BridgeConfig[port=" + port + ", model=" + geminiModel + ", atlas=" + atlasBaseUrl
                + ", maxCallDuration=" + maxCallDuration + ", maxInvalidAttempts=" + maxInvalidAttempts + "]";
    }
}
