package com.atlas.assist.integration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AccountIntegrationTest extends AbstractIntegrationTest {

    @Test
    void returnsAnAccountInTheCallersTenantWithAMaskedPhoneNumber() throws Exception {
        mockMvc.perform(get("/api/accounts/ACC-KE-1001").header(HttpHeaders.AUTHORIZATION, TOKEN_KE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value("ACC-KE-1001"))
                .andExpect(jsonPath("$.customerName").value("Amina Otieno"))
                .andExpect(jsonPath("$.maskedPhoneNumber").value("*********0101"));
    }

    @Test
    void anotherTenantsAccountLooksExactlyLikeAMissingOne() throws Exception {
        // ACC-UG-2001 exists, but only in tenant-ug: tenant-ke must get 404, not 403.
        mockMvc.perform(get("/api/accounts/ACC-UG-2001").header(HttpHeaders.AUTHORIZATION, TOKEN_KE))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/accounts/ACC-KE-1001").header(HttpHeaders.AUTHORIZATION, TOKEN_UG))
                .andExpect(status().isNotFound());
    }

    @Test
    void unknownAccountReturns404() throws Exception {
        mockMvc.perform(get("/api/accounts/ACC-KE-9999").header(HttpHeaders.AUTHORIZATION, TOKEN_KE))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Not found"));
    }

    @Test
    void malformedAccountNumberReturns400() throws Exception {
        mockMvc.perform(get("/api/accounts/acc_lower").header(HttpHeaders.AUTHORIZATION, TOKEN_KE))
                .andExpect(status().isBadRequest());
    }
}
