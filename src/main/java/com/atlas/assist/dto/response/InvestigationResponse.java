package com.atlas.assist.dto.response;

import com.atlas.assist.entity.PaymentInvestigation;
import com.atlas.assist.enums.CaseType;
import com.atlas.assist.enums.InvestigationOutcome;
import com.atlas.assist.model.InvestigationDecision;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;
import java.util.UUID;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record InvestigationResponse(
        UUID investigationId,
        String accountNumber,
        String paymentReference,
        InvestigationOutcome outcome,
        String token,
        boolean caseEligible,
        CaseType eligibleCaseType,
        boolean retryable,
        String message,
        OffsetDateTime investigatedAt) {

    public static InvestigationResponse of(PaymentInvestigation investigation, String accountNumber,
                                    InvestigationDecision decision) {
        return new InvestigationResponse(
                investigation.getId(),
                accountNumber,
                investigation.getPaymentReference(),
                decision.outcome(),
                decision.token(),
                decision.caseEligible(),
                decision.eligibleCaseType(),
                decision.retryable(),
                decision.message(),
                investigation.getCreatedAt());
    }
}
