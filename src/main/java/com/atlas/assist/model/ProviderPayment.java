package com.atlas.assist.model;

import com.atlas.assist.enums.ProviderPaymentStatus;

/** A payment as reported by the payment provider. {@code token} is null when none was issued. */
public record ProviderPayment(
        String tenantId,
        String accountNumber,
        String paymentReference,
        ProviderPaymentStatus status,
        String token) {

    public boolean hasToken() {
        return token != null && !token.isBlank();
    }

    /** Never print the token, even by accident in a log statement. */
    @Override
    public String toString() {
        return "ProviderPayment[reference=" + paymentReference + ", status=" + status + ", hasToken=" + hasToken() + "]";
    }
}
