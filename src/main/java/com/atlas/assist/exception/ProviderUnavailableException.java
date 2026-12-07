package com.atlas.assist.exception;

/** The provider couldn't answer. The payment's real state is unknown, so it must never be treated as "not found". */
public class ProviderUnavailableException extends RuntimeException {

    public ProviderUnavailableException(String message) {
        super(message);
    }

    public ProviderUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
