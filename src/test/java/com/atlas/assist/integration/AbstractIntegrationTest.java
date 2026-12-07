package com.atlas.assist.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Runs the full application against a real PostgreSQL in Docker, with Flyway migrations and demo data.
 * The scheduled retry job is switched off so tests control exactly when notifications are retried.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "atlas.notifications.retry.enabled=false")
@AutoConfigureMockMvc
public abstract class AbstractIntegrationTest {

    protected static final String TOKEN_KE = "Bearer demo-agent-token-ke";
    protected static final String TOKEN_UG = "Bearer demo-agent-token-ug";

    // One container shared by all integration test classes (started once, stopped by Testcontainers on JVM exit).
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        POSTGRES.start();
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    protected ResultActions investigate(String token, String accountNumber, String reference) throws Exception {
        return mockMvc.perform(post("/api/payment-investigations")
                .header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"accountNumber\":\"%s\",\"paymentReference\":\"%s\"}".formatted(accountNumber, reference)));
    }

    /** Runs an investigation and returns its id. */
    protected UUID investigationId(String token, String accountNumber, String reference) throws Exception {
        String body = investigate(token, accountNumber, reference).andReturn().getResponse().getContentAsString();
        return UUID.fromString(objectMapper.readTree(body).get("investigationId").asText());
    }

    protected ResultActions createCase(String token, String idempotencyKey, UUID investigationId, String notes)
            throws Exception {
        return mockMvc.perform(post("/api/support-cases")
                .header(HttpHeaders.AUTHORIZATION, token)
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(new CaseBody(investigationId, notes))));
    }

    protected JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }

    protected static String newKey() {
        return UUID.randomUUID().toString();
    }

    protected record CaseBody(UUID investigationId, String notes) {
    }
}
