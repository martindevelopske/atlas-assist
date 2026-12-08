package com.atlas.voice.call;

import com.atlas.voice.atlas.ApiResponse;
import com.atlas.voice.atlas.AtlasApi;
import com.atlas.voice.atlas.AtlasUnavailableException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** In-memory Atlas API with scripted responses, recording what the voice agent asked for. */
class FakeAtlas implements AtlasApi {

    static final ObjectMapper JSON = new ObjectMapper();

    final List<String> investigations = new ArrayList<>();
    final List<String> idempotencyKeys = new ArrayList<>();
    ApiResponse investigateResponse;
    ApiResponse createResponse;
    boolean unavailable;

    static ApiResponse response(int status, String json) {
        try {
            return new ApiResponse(status, JSON.readTree(json));
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
    }

    static ApiResponse investigation(UUID id, String outcome, boolean eligible, String token) {
        return response(201, """
                {"investigationId":"%s","outcome":"%s","caseEligible":%s,%s"retryable":false,
                 "message":"result for %s"%s}
                """.formatted(id, outcome, eligible,
                eligible ? "\"eligibleCaseType\":\"PAYMENT_REVIEW\"," : "",
                outcome, token == null ? "" : ",\"token\":\"" + token + "\""));
    }

    @Override
    public ApiResponse investigate(String accountNumber, String paymentReference) throws AtlasUnavailableException {
        investigations.add(accountNumber + "|" + paymentReference);
        if (unavailable) {
            throw new AtlasUnavailableException("down");
        }
        return investigateResponse;
    }

    @Override
    public ApiResponse createCase(UUID investigationId, String notes, String idempotencyKey)
            throws AtlasUnavailableException {
        idempotencyKeys.add(idempotencyKey);
        if (unavailable) {
            throw new AtlasUnavailableException("down");
        }
        return createResponse;
    }
}
