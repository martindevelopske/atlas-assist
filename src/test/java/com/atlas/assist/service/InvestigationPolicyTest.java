package com.atlas.assist.service;

import com.atlas.assist.enums.CaseType;
import com.atlas.assist.enums.InvestigationOutcome;
import com.atlas.assist.enums.ProviderPaymentStatus;
import com.atlas.assist.model.InvestigationDecision;
import com.atlas.assist.model.PaymentLookup;
import com.atlas.assist.model.ProviderPayment;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** One test per row of the investigation rules table. */
class InvestigationPolicyTest {

    private final InvestigationPolicy policy = new InvestigationPolicy();

    @Test
    void appliedWithTokenReturnsTheExistingTokenAndAllowsNoCase() {
        InvestigationDecision decision = policy.decide(found(ProviderPaymentStatus.APPLIED, "4821-7730-1195"));

        assertThat(decision.outcome()).isEqualTo(InvestigationOutcome.APPLIED_TOKEN_AVAILABLE);
        assertThat(decision.token()).isEqualTo("4821-7730-1195");
        assertThat(decision.caseEligible()).isFalse();
        assertThat(decision.retryable()).isFalse();
    }

    @Test
    void appliedWithoutTokenAllowsAReviewCase() {
        InvestigationDecision decision = policy.decide(found(ProviderPaymentStatus.APPLIED, null));

        assertThat(decision.outcome()).isEqualTo(InvestigationOutcome.APPLIED_TOKEN_MISSING);
        assertThat(decision.token()).isNull();
        assertThat(decision.eligibleCaseType()).isEqualTo(CaseType.PAYMENT_REVIEW);
    }

    @Test
    void blankTokenCountsAsMissing() {
        InvestigationDecision decision = policy.decide(found(ProviderPaymentStatus.APPLIED, "  "));

        assertThat(decision.outcome()).isEqualTo(InvestigationOutcome.APPLIED_TOKEN_MISSING);
        assertThat(decision.token()).isNull();
    }

    @Test
    void pendingAdvisesWaitingAndAllowsNoCase() {
        InvestigationDecision decision = policy.decide(found(ProviderPaymentStatus.PENDING, null));

        assertThat(decision.outcome()).isEqualTo(InvestigationOutcome.PENDING);
        assertThat(decision.caseEligible()).isFalse();
        assertThat(decision.message()).containsIgnoringCase("wait");
    }

    @Test
    void reversedAllowsAReviewCaseAndNeverReturnsAToken() {
        // Even if the provider still reports a token, a reversed payment must not unlock anything.
        InvestigationDecision decision = policy.decide(found(ProviderPaymentStatus.REVERSED, "1111-2222-3333"));

        assertThat(decision.outcome()).isEqualTo(InvestigationOutcome.REVERSED);
        assertThat(decision.token()).isNull();
        assertThat(decision.eligibleCaseType()).isEqualTo(CaseType.PAYMENT_REVIEW);
    }

    @Test
    void notFoundAllowsAMissingPaymentCase() {
        InvestigationDecision decision = policy.decide(new PaymentLookup.NotFound());

        assertThat(decision.outcome()).isEqualTo(InvestigationOutcome.NOT_FOUND);
        assertThat(decision.eligibleCaseType()).isEqualTo(CaseType.MISSING_PAYMENT);
    }

    @Test
    void providerUnavailableAdvisesRetryAndNeverReportsThePaymentMissing() {
        InvestigationDecision decision = policy.decide(new PaymentLookup.Unavailable());

        assertThat(decision.outcome()).isEqualTo(InvestigationOutcome.PROVIDER_UNAVAILABLE);
        assertThat(decision.outcome()).isNotEqualTo(InvestigationOutcome.NOT_FOUND);
        assertThat(decision.caseEligible()).isFalse();
        assertThat(decision.retryable()).isTrue();
        assertThat(decision.token()).isNull();
    }

    private static PaymentLookup found(ProviderPaymentStatus status, String token) {
        return new PaymentLookup.Found(
                new ProviderPayment("tenant-ke", "ACC-KE-1001", "PAY-TEST-001", status, token));
    }
}
