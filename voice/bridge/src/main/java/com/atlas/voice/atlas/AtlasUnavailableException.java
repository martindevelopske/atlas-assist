package com.atlas.voice.atlas;

/** The Atlas API could not be reached, timed out, or failed with a 5xx. */
public class AtlasUnavailableException extends Exception {

    public AtlasUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }

    public AtlasUnavailableException(String message) {
        super(message);
    }
}
