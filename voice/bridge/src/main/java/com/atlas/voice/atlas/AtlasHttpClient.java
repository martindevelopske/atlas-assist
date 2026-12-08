package com.atlas.voice.atlas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.MissingNode;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

/**
 * Calls the Atlas Assist REST API with the tenant token configured on the server.
 * The caller's words never choose the tenant: spoken account details are not authentication.
 */
public final class AtlasHttpClient implements AtlasApi {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
    private final String baseUrl;
    private final String tenantToken;

    public AtlasHttpClient(String baseUrl, String tenantToken) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
        this.tenantToken = tenantToken;
    }

    @Override
    public ApiResponse investigate(String accountNumber, String paymentReference) throws AtlasUnavailableException {
        return post("/api/payment-investigations",
                Map.of("accountNumber", accountNumber, "paymentReference", paymentReference), null);
    }

    @Override
    public ApiResponse createCase(UUID investigationId, String notes, String idempotencyKey)
            throws AtlasUnavailableException {
        return post("/api/support-cases",
                Map.of("investigationId", investigationId.toString(), "notes", notes), idempotencyKey);
    }

    private ApiResponse post(String path, Map<String, Object> body, String idempotencyKey)
            throws AtlasUnavailableException {
        try {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                    .timeout(TIMEOUT)
                    .header("Authorization", "Bearer " + tenantToken)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)));
            if (idempotencyKey != null) {
                request.header("Idempotency-Key", idempotencyKey);
            }
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 500) {
                throw new AtlasUnavailableException("Atlas API returned " + response.statusCode());
            }
            return new ApiResponse(response.statusCode(), parse(response.body()));
        } catch (IOException e) {
            throw new AtlasUnavailableException("Atlas API unreachable", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AtlasUnavailableException("Interrupted calling the Atlas API", e);
        }
    }

    private static JsonNode parse(String body) {
        try {
            return body == null || body.isBlank() ? MissingNode.getInstance() : JSON.readTree(body);
        } catch (IOException e) {
            return MissingNode.getInstance();
        }
    }
}
