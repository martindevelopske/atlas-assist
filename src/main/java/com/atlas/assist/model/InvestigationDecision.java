package com.atlas.assist.model;

import com.atlas.assist.enums.CaseType;
import com.atlas.assist.enums.InvestigationOutcome;

/**
 * What the agent should do about a payment.
 *
 * @param token            the existing token to share, only for APPLIED_TOKEN_AVAILABLE
 * @param eligibleCaseType the case that may be raised, or null if no case is allowed
 * @param retryable        true when the agent should try again later
 */
public record InvestigationDecision(
        InvestigationOutcome outcome,
        String token,
        CaseType eligibleCaseType,
        boolean retryable,
        String message) {

    public boolean caseEligible() {
        return eligibleCaseType != null;
    }
}
