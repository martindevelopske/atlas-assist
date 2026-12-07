package com.atlas.assist.scheduler;

import com.atlas.assist.enums.NotificationStatus;
import com.atlas.assist.repository.SupportCaseRepository;
import com.atlas.assist.service.CaseNotifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.EnumSet;

/**
 * Retries notifications that failed, or that were never sent because the app stopped after
 * saving the case. A system job: it works across tenants, using each case's own tenant.
 */
@Component
@ConditionalOnProperty(name = "atlas.notifications.retry.enabled", havingValue = "true", matchIfMissing = true)
public class NotificationRetryJob {

    private static final Logger log = LoggerFactory.getLogger(NotificationRetryJob.class);

    private final SupportCaseRepository repository;
    private final CaseNotifier notifier;
    private final Clock clock;
    private final int maxAttempts;
    private final Duration minAge;

    public NotificationRetryJob(SupportCaseRepository repository, CaseNotifier notifier, Clock clock,
                                @Value("${atlas.notifications.retry.max-attempts:5}") int maxAttempts,
                                @Value("${atlas.notifications.retry.min-age:PT30S}") Duration minAge) {
        this.repository = repository;
        this.notifier = notifier;
        this.clock = clock;
        this.maxAttempts = maxAttempts;
        this.minAge = minAge;
    }

    @Scheduled(fixedDelayString = "${atlas.notifications.retry.delay:PT1M}")
    public void retryPendingNotifications() {
        var due = repository.findNotificationsToRetry(
                EnumSet.of(NotificationStatus.PENDING, NotificationStatus.FAILED), maxAttempts,
                OffsetDateTime.now(clock).minus(minAge), PageRequest.of(0, 50));
        if (!due.isEmpty()) {
            log.info("Retrying {} case notification(s)", due.size());
        }
        due.forEach(notifier::notifyCaseOpened);
    }
}
