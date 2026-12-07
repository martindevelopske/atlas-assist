package com.atlas.assist.exception;

/** A well-formed request that the business rules don't allow (HTTP 422). */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
