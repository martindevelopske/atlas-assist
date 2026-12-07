package com.atlas.assist.model;

import java.util.UUID;

/** Tells the customer a support case was opened for their payment. */
public record CaseNotification(
        String tenantId,
        UUID caseId,
        String accountNumber,
        String phoneNumber,
        String paymentReference) {

    @Override
    public String toString() {
        return "CaseNotification[caseId=" + caseId + ", reference=" + paymentReference + "]";
    }
}
