package com.atlas.assist.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record InvestigateRequest(
        @Schema(example = "ACC-KE-1001")
        @NotBlank @Pattern(regexp = "[A-Z0-9-]{3,30}", message = "must be 3-30 characters: A-Z, 0-9 or '-'")
        String accountNumber,

        @Schema(example = "PAY-APPLIED-001")
        @NotBlank @Pattern(regexp = "[A-Z0-9-]{3,50}", message = "must be 3-50 characters: A-Z, 0-9 or '-'")
        String paymentReference) {
}
