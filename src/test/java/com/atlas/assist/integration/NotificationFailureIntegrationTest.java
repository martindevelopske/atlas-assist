package com.atlas.assist.integration;

import com.atlas.assist.client.NotificationClient;
import com.atlas.assist.enums.NotificationStatus;
import com.atlas.assist.exception.NotificationFailedException;
import com.atlas.assist.repository.SupportCaseRepository;
import com.atlas.assist.scheduler.NotificationRetryJob;
import com.atlas.assist.service.CaseNotifier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationFailureIntegrationTest extends AbstractIntegrationTest {

    @MockitoBean
    NotificationClient notificationClient;

    @Autowired
    SupportCaseRepository caseRepository;

    @Autowired
    CaseNotifier caseNotifier;

    @Test
    void aFailedNotificationKeepsTheCaseAndIsRetriedLater() throws Exception {
        doThrow(new NotificationFailedException("SMS gateway down")).when(notificationClient).send(any());
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-NOTOKEN-002");

        // The request still succeeds and the case is saved, flagged for retry.
        String id = json(createCase(TOKEN_KE, newKey(), investigation, "Notify me")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.notificationStatus").value("FAILED"))).get("id").asText();

        mockMvc.perform(get("/api/support-cases/" + id).header(HttpHeaders.AUTHORIZATION, TOKEN_KE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"));

        // Gateway recovers; the retry job (run here with a clock 5 minutes ahead) delivers it.
        doNothing().when(notificationClient).send(any());
        Clock later = Clock.fixed(Instant.now().plus(Duration.ofMinutes(5)), ZoneOffset.UTC);
        new NotificationRetryJob(caseRepository, caseNotifier, later, 5, Duration.ofSeconds(30))
                .retryPendingNotifications();

        var supportCase = caseRepository.findById(UUID.fromString(id)).orElseThrow();
        assertThat(supportCase.getNotificationStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(supportCase.getNotificationAttempts()).isEqualTo(2);
    }

    @Test
    void retriesStopAfterTheMaximumNumberOfAttempts() throws Exception {
        doThrow(new NotificationFailedException("SMS gateway down")).when(notificationClient).send(any());
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-REVERSED-004");
        UUID id = UUID.fromString(json(createCase(TOKEN_KE, newKey(), investigation, "Keeps failing")).get("id").asText());

        Clock later = Clock.fixed(Instant.now().plus(Duration.ofMinutes(5)), ZoneOffset.UTC);
        NotificationRetryJob job = new NotificationRetryJob(caseRepository, caseNotifier, later, 3, Duration.ofSeconds(30));
        for (int i = 0; i < 5; i++) {
            job.retryPendingNotifications();
        }

        var supportCase = caseRepository.findById(id).orElseThrow();
        assertThat(supportCase.getNotificationStatus()).isEqualTo(NotificationStatus.FAILED);
        assertThat(supportCase.getNotificationAttempts()).isEqualTo(3);
    }
}
