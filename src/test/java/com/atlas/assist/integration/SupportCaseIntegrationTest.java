package com.atlas.assist.integration;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SupportCaseIntegrationTest extends AbstractIntegrationTest {

    @Test
    void createsACaseFromAnEligibleInvestigation() throws Exception {
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-NOTOKEN-002");

        createCase(TOKEN_KE, newKey(), investigation, "Paid on Friday, lamp still locked")
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, containsString("/api/support-cases/")))
                .andExpect(jsonPath("$.investigationId").value(investigation.toString()))
                .andExpect(jsonPath("$.accountNumber").value("ACC-KE-1001"))
                .andExpect(jsonPath("$.paymentReference").value("PAY-NOTOKEN-002"))
                .andExpect(jsonPath("$.caseType").value("PAYMENT_REVIEW"))
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.notificationStatus").value("SENT"));
    }

    @Test
    void missingPaymentInvestigationCreatesAMissingPaymentCase() throws Exception {
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-NOWHERE-777");

        createCase(TOKEN_KE, newKey(), investigation, "Customer has an M-Pesa receipt")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.caseType").value("MISSING_PAYMENT"));
    }

    @Test
    void retryWithTheSameKeyAndBodyReturnsTheSameCase() throws Exception {
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-REVERSED-004");
        String key = newKey();

        JsonNode first = json(createCase(TOKEN_KE, key, investigation, "Reversed by bank")
                .andExpect(status().isCreated()));
        JsonNode retry = json(createCase(TOKEN_KE, key, investigation, "Reversed by bank")
                .andExpect(status().isOk())
                .andExpect(header().string("Idempotent-Replayed", "true")));

        assertThat(retry.get("id").asText()).isEqualTo(first.get("id").asText());
    }

    @Test
    void retryIgnoresSurroundingWhitespaceInNotes() throws Exception {
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-REVERSED-004");
        String key = newKey();

        createCase(TOKEN_KE, key, investigation, "Reversed by bank").andExpect(status().isCreated());
        createCase(TOKEN_KE, key, investigation, "  Reversed by bank \n").andExpect(status().isOk());
    }

    @Test
    void reusingAKeyWithADifferentBodyIsAConflict() throws Exception {
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-REVERSED-004");
        String key = newKey();

        createCase(TOKEN_KE, key, investigation, "First description").andExpect(status().isCreated());
        createCase(TOKEN_KE, key, investigation, "A different description")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("different request")));
    }

    @Test
    void reusingAKeyForAnotherInvestigationIsAConflict() throws Exception {
        UUID first = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-REVERSED-004");
        UUID second = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-NOTOKEN-002");
        String key = newKey();

        createCase(TOKEN_KE, key, first, "Same notes").andExpect(status().isCreated());
        createCase(TOKEN_KE, key, second, "Same notes").andExpect(status().isConflict());
    }

    @Test
    void anInvestigationCanOnlyHaveOneCase() throws Exception {
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-REVERSED-004");

        createCase(TOKEN_KE, newKey(), investigation, "First").andExpect(status().isCreated());
        createCase(TOKEN_KE, newKey(), investigation, "Second")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(containsString("already exists")));
    }

    @Test
    void ineligibleOutcomesCannotCreateACase() throws Exception {
        for (String reference : new String[]{"PAY-APPLIED-001", "PAY-PENDING-003", "PAY-DOWN-001"}) {
            UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", reference);
            createCase(TOKEN_KE, newKey(), investigation, "Should not be allowed")
                    .andExpect(status().isUnprocessableEntity());
        }
    }

    @Test
    void unknownInvestigationReturns404() throws Exception {
        createCase(TOKEN_KE, newKey(), UUID.randomUUID(), "No such investigation")
                .andExpect(status().isNotFound());
    }

    @Test
    void cannotCreateACaseFromAnotherTenantsInvestigation() throws Exception {
        UUID kenyaInvestigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-REVERSED-004");

        createCase(TOKEN_UG, newKey(), kenyaInvestigation, "Not my tenant")
                .andExpect(status().isNotFound());
    }

    @Test
    void getReturnsOwnCasesOnly() throws Exception {
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-NOTOKEN-002");
        String id = json(createCase(TOKEN_KE, newKey(), investigation, "Visible to KE only")).get("id").asText();

        mockMvc.perform(get("/api/support-cases/" + id).header(HttpHeaders.AUTHORIZATION, TOKEN_KE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
        mockMvc.perform(get("/api/support-cases/" + id).header(HttpHeaders.AUTHORIZATION, TOKEN_UG))
                .andExpect(status().isNotFound());
    }

    @Test
    void listIsPaginatedAndScopedToTheTenant() throws Exception {
        for (int i = 0; i < 3; i++) {
            UUID investigation = investigationId(TOKEN_UG, "ACC-UG-2001", "PAY-REVERSED-102");
            createCase(TOKEN_UG, newKey(), investigation, "Uganda case " + i).andExpect(status().isCreated());
        }

        JsonNode page = json(mockMvc.perform(get("/api/support-cases?page=0&size=2")
                        .header(HttpHeaders.AUTHORIZATION, TOKEN_UG))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.content.length()").value(2)));

        assertThat(page.get("totalElements").asLong()).isGreaterThanOrEqualTo(3);
        page.get("content").forEach(c -> assertThat(c.get("accountNumber").asText()).startsWith("ACC-UG-"));

        JsonNode kenya = json(mockMvc.perform(get("/api/support-cases?size=100")
                .header(HttpHeaders.AUTHORIZATION, TOKEN_KE)));
        kenya.get("content").forEach(c -> assertThat(c.get("accountNumber").asText()).startsWith("ACC-KE-"));
    }

    @Test
    void rejectsInvalidPaging() throws Exception {
        mockMvc.perform(get("/api/support-cases?size=500").header(HttpHeaders.AUTHORIZATION, TOKEN_KE))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/support-cases?page=-1").header(HttpHeaders.AUTHORIZATION, TOKEN_KE))
                .andExpect(status().isBadRequest());
    }

    @Test
    void idempotencyKeyIsRequiredAndValidated() throws Exception {
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-REVERSED-004");
        String body = objectMapper.writeValueAsString(new CaseBody(investigation, "notes"));

        mockMvc.perform(post("/api/support-cases").header(HttpHeaders.AUTHORIZATION, TOKEN_KE)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        createCase(TOKEN_KE, "bad key!", investigation, "notes").andExpect(status().isBadRequest());
    }

    @Test
    void notesAreRequired() throws Exception {
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-REVERSED-004");

        createCase(TOKEN_KE, newKey(), investigation, "  ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.notes").exists());
    }
}
