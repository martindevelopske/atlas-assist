package com.atlas.voice.agent;

import java.util.Map;

/** A live, speech-to-speech AI session for one call. */
public interface VoiceAgent extends AutoCloseable {

    /** Caller audio: 16-bit little-endian mono PCM at 16 kHz. */
    void sendAudio(byte[] pcm16k);

    /** A text instruction from the bridge (not the caller), e.g. "greet the caller". */
    void sendInstruction(String text);

    void sendToolResult(String callId, String name, Map<String, Object> result);

    @Override
    void close();
}
