package com.atlas.assist.util;

import com.atlas.assist.dto.request.CreateSupportCaseRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Fingerprints a create-case request, so a retry with the same Idempotency-Key can be told
 * apart from a different request that reuses the key.
 */
public final class RequestHasher {

    private RequestHasher() {
    }

    public static String hash(CreateSupportCaseRequest request) {
        String canonical = request.investigationId() + "\n" + request.notes().strip();
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is always available on the JVM", e);
        }
    }
}
