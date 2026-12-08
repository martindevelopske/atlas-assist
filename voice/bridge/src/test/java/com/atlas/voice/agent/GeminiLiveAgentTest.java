package com.atlas.voice.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GeminiLiveAgentTest {

    @Test
    void setupDeclaresAudioOutputTranscriptsAndTheThreeTools() {
        GeminiLiveAgent.Settings settings = new GeminiLiveAgent.Settings(
                "key", "gemini-test-live", "Kore", "wss://example", "Be helpful.");

        JsonNode setup = new ObjectMapper().valueToTree(GeminiLiveAgent.setupMessage(settings)).get("setup");

        assertThat(setup.path("model").asText()).isEqualTo("models/gemini-test-live");
        assertThat(setup.path("generationConfig").path("responseModalities").get(0).asText()).isEqualTo("AUDIO");
        assertThat(setup.at("/generationConfig/speechConfig/voiceConfig/prebuiltVoiceConfig/voiceName").asText())
                .isEqualTo("Kore");
        assertThat(setup.at("/systemInstruction/parts/0/text").asText()).isEqualTo("Be helpful.");
        assertThat(setup.has("inputAudioTranscription")).isTrue();
        assertThat(setup.has("outputAudioTranscription")).isTrue();
        assertThat(setup.at("/tools/0/functionDeclarations").findValuesAsText("name"))
                .contains("investigate_payment", "create_support_case", "end_call");
        // the API key is sent as a header, never inside messages
        assertThat(setup.toString()).doesNotContain("\"key\"");
    }

    @Test
    void voiceIsOptional() {
        GeminiLiveAgent.Settings settings = new GeminiLiveAgent.Settings("k", "m", "", "wss://example", "p");

        JsonNode setup = new ObjectMapper().valueToTree(GeminiLiveAgent.setupMessage(settings)).get("setup");

        assertThat(setup.path("generationConfig").has("speechConfig")).isFalse();
    }
}
