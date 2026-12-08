package com.atlas.voice.agent;

import com.fasterxml.jackson.databind.JsonNode;

/** Events from the AI session. Called on the agent's own threads. */
public interface VoiceAgentListener {

    /** Model speech: 16-bit little-endian mono PCM at 24 kHz. */
    void onAudio(byte[] pcm24k);

    /** The caller started talking over the model; stop playing what is queued. */
    void onInterrupted();

    void onToolCall(String callId, String name, JsonNode args);

    /** Partial transcript of what the caller said. */
    void onCallerTranscript(String text);

    /** Partial transcript of what the model said. */
    void onAgentTranscript(String text);

    void onTurnComplete();

    /** The session ended. {@code error} is true when it ended unexpectedly. */
    void onClosed(String reason, boolean error);
}
