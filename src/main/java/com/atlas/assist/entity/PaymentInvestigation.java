package com.atlas.assist.entity;

import com.atlas.assist.enums.CaseType;
import com.atlas.assist.enums.InvestigationOutcome;
import com.atlas.assist.model.InvestigationDecision;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * A recorded investigation. The token itself is not stored: it is returned to the agent
 * once and fetched again from the provider if needed.
 */
@Entity
@Table(name = "payment_investigation")
public class PaymentInvestigation {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private String tenantId;

    @Column(name = "account_id", nullable = false, updatable = false)
    private Long accountId;

    @Column(name = "payment_reference", nullable = false, updatable = false)
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private InvestigationOutcome outcome;

    @Column(name = "token_available", nullable = false, updatable = false)
    private boolean tokenAvailable;

    @Column(name = "case_eligible", nullable = false, updatable = false)
    private boolean caseEligible;

    @Enumerated(EnumType.STRING)
    @Column(name = "eligible_case_type", updatable = false)
    private CaseType eligibleCaseType;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected PaymentInvestigation() {
    }

    public PaymentInvestigation(String tenantId, Long accountId, String paymentReference,
                                InvestigationDecision decision, OffsetDateTime createdAt) {
        this.id = UUID.randomUUID();
        this.tenantId = tenantId;
        this.accountId = accountId;
        this.paymentReference = paymentReference;
        this.outcome = decision.outcome();
        this.tokenAvailable = decision.token() != null;
        this.caseEligible = decision.caseEligible();
        this.eligibleCaseType = decision.eligibleCaseType();
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public Long getAccountId() {
        return accountId;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public InvestigationOutcome getOutcome() {
        return outcome;
    }

    public boolean isTokenAvailable() {
        return tokenAvailable;
    }

    public boolean isCaseEligible() {
        return caseEligible;
    }

    public CaseType getEligibleCaseType() {
        return eligibleCaseType;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
