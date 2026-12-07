package com.atlas.assist.exception;

/**
 * Also used when a resource exists but belongs to another tenant, so callers can't
 * discover other tenants' data by probing ids.
 */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
