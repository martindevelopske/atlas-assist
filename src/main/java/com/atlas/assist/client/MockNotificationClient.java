package com.atlas.assist.client;

import com.atlas.assist.exception.NotificationFailedException;
import com.atlas.assist.model.CaseNotification;
import com.atlas.assist.util.Masking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Deterministic mock SMS sender. Accounts listed in {@code atlas.notifications.failing-accounts}
 * always fail, so the "notification failed" path can be demonstrated and tested.
 */
@Component
public class MockNotificationClient implements NotificationClient {

    private static final Logger log = LoggerFactory.getLogger(MockNotificationClient.class);

    private final Set<String> failingAccounts;

    public MockNotificationClient(@Value("${atlas.notifications.failing-accounts:}") Set<String> failingAccounts) {
        this.failingAccounts = Set.copyOf(failingAccounts);
    }

    @Override
    public void send(CaseNotification notification) {
        if (failingAccounts.contains(notification.accountNumber())) {
            throw new NotificationFailedException("SMS gateway rejected the message");
        }
        log.info("SMS sent to {} for case {}", Masking.maskTail(notification.phoneNumber()), notification.caseId());
    }
}
