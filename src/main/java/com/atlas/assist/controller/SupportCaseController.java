package com.atlas.assist.controller;

import com.atlas.assist.dto.request.CreateSupportCaseRequest;
import com.atlas.assist.dto.response.PageResponse;
import com.atlas.assist.dto.response.SupportCaseResponse;
import com.atlas.assist.model.CaseCreation;
import com.atlas.assist.service.SupportCaseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.UUID;

@RestController
@RequestMapping("/api/support-cases")
@Tag(name = "Support cases")
public class SupportCaseController {

    static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    static final String REPLAYED_HEADER = "Idempotent-Replayed";

    private final SupportCaseService service;

    public SupportCaseController(SupportCaseService service) {
        this.service = service;
    }

    @PostMapping
    @Operation(summary = "Create a support case from an eligible investigation",
            description = "Idempotent: retrying with the same Idempotency-Key and body returns the same case (200); "
                    + "reusing the key with a different body returns 409.")
    public ResponseEntity<SupportCaseResponse> create(
            @Parameter(description = "Unique per logical request, e.g. a UUID", required = true)
            @RequestHeader(IDEMPOTENCY_KEY)
            @Pattern(regexp = "[A-Za-z0-9_-]{8,100}", message = "must be 8-100 characters: letters, digits, '-' or '_'")
            String idempotencyKey,
            @Valid @RequestBody CreateSupportCaseRequest request) {
        CaseCreation result = service.create(idempotencyKey, request);
        SupportCaseResponse body = SupportCaseResponse.from(result.supportCase());
        if (!result.created()) {
            return ResponseEntity.ok().header(REPLAYED_HEADER, "true").body(body);
        }
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(body.id()).toUri();
        return ResponseEntity.created(location).body(body);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a support case in the caller's tenant")
    public SupportCaseResponse get(@PathVariable UUID id) {
        return SupportCaseResponse.from(service.get(id));
    }

    @GetMapping
    @Operation(summary = "List the caller's tenant's support cases, newest first")
    public PageResponse<SupportCaseResponse> list(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return service.list(page, size);
    }
}
