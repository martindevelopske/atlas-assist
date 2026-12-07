package com.atlas.assist.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateSupportCaseRequest(
        @Schema(description = "An investigation that allows a case (caseEligible = true)")
        @NotNull
        UUID investigationId,

        @Schema(example = "Customer paid via M-Pesa on Friday but the lamp is still locked.")
        @NotBlank @Size(max = 1000)
        String notes) {
}
