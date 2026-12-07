package com.atlas.assist.exception;

/** The request clashes with existing state, e.g. an idempotency key reused with a different payload. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
