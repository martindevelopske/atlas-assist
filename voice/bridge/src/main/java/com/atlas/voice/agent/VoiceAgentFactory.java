package com.atlas.voice.agent;

/** Opens a new AI session per call. */
@FunctionalInterface
public interface VoiceAgentFactory {

    /** Connects and returns once the session is ready to receive audio. */
    VoiceAgent connect(VoiceAgentListener listener) throws Exception;
}
