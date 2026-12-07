package com.atlas.assist.controller;

import com.atlas.assist.dto.request.InvestigateRequest;
import com.atlas.assist.dto.response.InvestigationResponse;
import com.atlas.assist.service.InvestigationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payment-investigations")
@Tag(name = "Payment investigations")
public class InvestigationController {

    private final InvestigationService investigationService;

    public InvestigationController(InvestigationService investigationService) {
        this.investigationService = investigationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Investigate a payment reference for an account in the caller's tenant")
    public InvestigationResponse investigate(@Valid @RequestBody InvestigateRequest request) {
        return investigationService.investigate(request);
    }
}
