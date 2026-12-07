package com.atlas.assist.dto.response;

import com.atlas.assist.entity.SupportCase;
import com.atlas.assist.enums.CaseStatus;
import com.atlas.assist.enums.CaseType;
import com.atlas.assist.enums.NotificationStatus;

import java.time.OffsetDateTime;
import java.util.UUID;

public record SupportCaseResponse(
        UUID id,
        UUID investigationId,
        String accountNumber,
        String paymentReference,
        CaseType caseType,
        CaseStatus status,
        String notes,
        NotificationStatus notificationStatus,
        OffsetDateTime createdAt) {

    public static SupportCaseResponse from(SupportCase c) {
        return new SupportCaseResponse(c.getId(), c.getInvestigationId(), c.getAccountNumber(),
                c.getPaymentReference(), c.getCaseType(), c.getStatus(), c.getNotes(),
                c.getNotificationStatus(), c.getCreatedAt());
    }
}
