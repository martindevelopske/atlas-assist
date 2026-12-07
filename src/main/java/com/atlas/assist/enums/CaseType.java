package com.atlas.assist.enums;

public enum CaseType {
    /** The payment exists but something went wrong after it: no token issued, or reversed. */
    PAYMENT_REVIEW,
    /** The provider confirms it has no record of the payment. */
    MISSING_PAYMENT
}
