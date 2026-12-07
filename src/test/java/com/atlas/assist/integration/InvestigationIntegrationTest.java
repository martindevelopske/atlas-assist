package com.atlas.assist.integration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class InvestigationIntegrationTest extends AbstractIntegrationTest {

    @Test
    void appliedPaymentReturnsTheExistingToken() throws Exception {
        investigate(TOKEN_KE, "ACC-KE-1001", "PAY-APPLIED-001")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.investigationId").value(notNullValue()))
                .andExpect(jsonPath("$.outcome").value("APPLIED_TOKEN_AVAILABLE"))
                .andExpect(jsonPath("$.token").value("4821-7730-1195"))
                .andExpect(jsonPath("$.caseEligible").value(false));
    }

    @Test
    void appliedPaymentWithoutTokenAllowsAReviewCase() throws Exception {
        investigate(TOKEN_KE, "ACC-KE-1001", "PAY-NOTOKEN-002")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcome").value("APPLIED_TOKEN_MISSING"))
                .andExpect(jsonPath("$.caseEligible").value(true))
                .andExpect(jsonPath("$.eligibleCaseType").value("PAYMENT_REVIEW"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void pendingPaymentAdvisesWaiting() throws Exception {
        investigate(TOKEN_KE, "ACC-KE-1001", "PAY-PENDING-003")
                .andExpect(jsonPath("$.outcome").value("PENDING"))
                .andExpect(jsonPath("$.caseEligible").value(false));
    }

    @Test
    void reversedPaymentAllowsAReviewCaseWithoutToken() throws Exception {
        investigate(TOKEN_KE, "ACC-KE-1001", "PAY-REVERSED-004")
                .andExpect(jsonPath("$.outcome").value("REVERSED"))
                .andExpect(jsonPath("$.eligibleCaseType").value("PAYMENT_REVIEW"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void unknownReferenceAllowsAMissingPaymentCase() throws Exception {
        investigate(TOKEN_KE, "ACC-KE-1001", "PAY-UNKNOWN-999")
                .andExpect(jsonPath("$.outcome").value("NOT_FOUND"))
                .andExpect(jsonPath("$.eligibleCaseType").value("MISSING_PAYMENT"));
    }

    @Test
    void providerOutageAdvisesRetryAndIsNeverReportedAsMissing() throws Exception {
        investigate(TOKEN_KE, "ACC-KE-1001", "PAY-DOWN-500")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.outcome").value("PROVIDER_UNAVAILABLE"))
                .andExpect(jsonPath("$.retryable").value(true))
                .andExpect(jsonPath("$.caseEligible").value(false));
    }

    @Test
    void cannotInvestigateAnotherTenantsAccount() throws Exception {
        investigate(TOKEN_KE, "ACC-UG-2001", "PAY-APPLIED-101")
                .andExpect(status().isNotFound());
    }

    @Test
    void cannotSeeAnotherTenantsPaymentThroughOwnAccount() throws Exception {
        // PAY-APPLIED-101 belongs to tenant-ug; looked up from a tenant-ke account it doesn't exist.
        investigate(TOKEN_KE, "ACC-KE-1001", "PAY-APPLIED-101")
                .andExpect(jsonPath("$.outcome").value("NOT_FOUND"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void invalidRequestReturnsFieldErrors() throws Exception {
        mockMvc.perform(post("/api/payment-investigations")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN_KE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"\",\"paymentReference\":\"bad ref!\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.accountNumber").exists())
                .andExpect(jsonPath("$.errors.paymentReference").exists());
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        mockMvc.perform(post("/api/payment-investigations")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN_KE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest());
    }
}
