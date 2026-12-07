package com.atlas.assist.entity;

import com.atlas.assist.enums.CaseStatus;
import com.atlas.assist.enums.CaseType;
import com.atlas.assist.enums.NotificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "support_case")
public class SupportCase {

    @Id
    private UUID id;

    @Column(name = "tenant_id", nullable = false, updatable = false)
    private String tenantId;

    @Column(name = "investigation_id", nullable = false, updatable = false)
    private UUID investigationId;

    @Column(name = "account_id", nullable = false, updatable = false)
    private Long accountId;

    @Column(name = "account_number", nullable = false, updatable = false)
    private String accountNumber;

    @Column(name = "payment_reference", nullable = false, updatable = false)
    private String paymentReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "case_type", nullable = false, updatable = false)
    private CaseType caseType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private CaseStatus status;

    @Column(nullable = false, updatable = false)
    private String notes;

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, updatable = false)
    private String requestHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_status", nullable = false)
    private NotificationStatus notificationStatus;

    @Column(name = "notification_attempts", nullable = false)
    private int notificationAttempts;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    protected SupportCase() {
    }

    public static SupportCase open(PaymentInvestigation investigation, CustomerAccount account, String notes,
                            String idempotencyKey, String requestHash, OffsetDateTime now) {
        SupportCase supportCase = new SupportCase();
        supportCase.id = UUID.randomUUID();
        supportCase.tenantId = investigation.getTenantId();
        supportCase.investigationId = investigation.getId();
        supportCase.accountId = account.getId();
        supportCase.accountNumber = account.getAccountNumber();
        supportCase.paymentReference = investigation.getPaymentReference();
        supportCase.caseType = investigation.getEligibleCaseType();
        supportCase.status = CaseStatus.OPEN;
        supportCase.notes = notes;
        supportCase.idempotencyKey = idempotencyKey;
        supportCase.requestHash = requestHash;
        supportCase.notificationStatus = NotificationStatus.PENDING;
        supportCase.notificationAttempts = 0;
        supportCase.createdAt = now;
        supportCase.updatedAt = now;
        return supportCase;
    }

    public UUID getId() {
        return id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public UUID getInvestigationId() {
        return investigationId;
    }

    public Long getAccountId() {
        return accountId;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public CaseType getCaseType() {
        return caseType;
    }

    public CaseStatus getStatus() {
        return status;
    }

    public String getNotes() {
        return notes;
    }

    public String getIdempotencyKey() {
        return idempotencyKey;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public NotificationStatus getNotificationStatus() {
        return notificationStatus;
    }

    public int getNotificationAttempts() {
        return notificationAttempts;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }
}
