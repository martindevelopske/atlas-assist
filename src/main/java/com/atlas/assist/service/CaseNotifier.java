package com.atlas.assist.service;

import com.atlas.assist.client.NotificationClient;
import com.atlas.assist.entity.CustomerAccount;
import com.atlas.assist.entity.SupportCase;
import com.atlas.assist.enums.NotificationStatus;
import com.atlas.assist.model.CaseNotification;
import com.atlas.assist.repository.CustomerAccountRepository;
import com.atlas.assist.repository.SupportCaseRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.OffsetDateTime;

/**
 * Sends the "case opened" notification and records the result. Never throws: a failed
 * notification must not undo or hide a case that was already saved.
 */
@Component
public class CaseNotifier {

    private static final Logger log = LoggerFactory.getLogger(CaseNotifier.class);

    private final NotificationClient notificationClient;
    private final CustomerAccountRepository accountRepository;
    private final SupportCaseRepository caseRepository;
    private final Clock clock;

    public CaseNotifier(NotificationClient notificationClient, CustomerAccountRepository accountRepository,
                        SupportCaseRepository caseRepository, Clock clock) {
        this.notificationClient = notificationClient;
        this.accountRepository = accountRepository;
        this.caseRepository = caseRepository;
        this.clock = clock;
    }

    public NotificationStatus notifyCaseOpened(SupportCase supportCase) {
        NotificationStatus result;
        try {
            CustomerAccount account = accountRepository.findById(supportCase.getAccountId()).orElseThrow();
            notificationClient.send(new CaseNotification(supportCase.getTenantId(), supportCase.getId(),
                    account.getAccountNumber(), account.getPhoneNumber(), supportCase.getPaymentReference()));
            result = NotificationStatus.SENT;
        } catch (RuntimeException e) {
            log.warn("Notification failed for case {} (attempt {}): {}", supportCase.getId(),
                    supportCase.getNotificationAttempts() + 1, e.getMessage());
            result = NotificationStatus.FAILED;
        }
        try {
            caseRepository.recordNotificationAttempt(supportCase.getId(), result, OffsetDateTime.now(clock));
        } catch (RuntimeException e) {
            // The case is safe; the retry job will pick it up again.
            log.error("Could not record notification result for case {}", supportCase.getId(), e);
        }
        return result;
    }
}
