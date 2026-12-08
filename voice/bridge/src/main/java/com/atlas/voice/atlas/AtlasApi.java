package com.atlas.voice.atlas;

import java.util.UUID;

/** The Atlas Assist endpoints the voice agent uses. */
public interface AtlasApi {

    ApiResponse investigate(String accountNumber, String paymentReference) throws AtlasUnavailableException;

    ApiResponse createCase(UUID investigationId, String notes, String idempotencyKey) throws AtlasUnavailableException;
}
