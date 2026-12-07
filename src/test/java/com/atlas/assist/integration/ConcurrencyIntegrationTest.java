package com.atlas.assist.integration;

import com.atlas.assist.repository.SupportCaseRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Fires simultaneous requests over real HTTP to prove the database constraints hold under races. */
class ConcurrencyIntegrationTest extends AbstractIntegrationTest {

    private static final int THREADS = 12;

    @LocalServerPort
    int port;

    @Autowired
    SupportCaseRepository caseRepository;

    @Test
    void simultaneousRetriesWithTheSameKeyCreateExactlyOneCase() throws Exception {
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-REVERSED-004");
        String key = newKey();

        List<Result> results = runConcurrently(() -> post(key, investigation, "Same retried request"));

        assertThat(results).extracting(Result::status).containsOnly(201, 200);
        assertThat(results).filteredOn(r -> r.status() == 201).hasSize(1);
        assertThat(results.stream().map(Result::caseId).collect(Collectors.toSet())).hasSize(1);
        assertThat(caseRepository.findByTenantIdAndIdempotencyKey("tenant-ke", key)).isPresent();
    }

    @Test
    void simultaneousCasesForOneInvestigationWithDifferentKeysCreateExactlyOne() throws Exception {
        UUID investigation = investigationId(TOKEN_KE, "ACC-KE-1001", "PAY-NOTOKEN-002");

        List<Result> results = runConcurrently(() -> post(newKey(), investigation, "Agent double-click"));

        assertThat(results).filteredOn(r -> r.status() == 201).hasSize(1);
        assertThat(results).filteredOn(r -> r.status() == 409).hasSize(THREADS - 1);
        assertThat(caseRepository.findByTenantIdAndInvestigationId("tenant-ke", investigation)).isPresent();
    }

    private List<Result> runConcurrently(Callable<Result> request) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(THREADS)) {
            List<Future<Result>> futures = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return request.call();
                }));
            }
            start.countDown();
            List<Result> results = new ArrayList<>();
            for (Future<Result> future : futures) {
                results.add(future.get());
            }
            return results;
        }
    }

    private Result post(String key, UUID investigation, String notes) throws Exception {
        String body = objectMapper.writeValueAsString(new CaseBody(investigation, notes));
        return RestClient.create("http://localhost:" + port).post()
                .uri("/api/support-cases")
                .header(HttpHeaders.AUTHORIZATION, TOKEN_KE)
                .header("Idempotency-Key", key)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .exchange((req, res) -> {
                    var json = objectMapper.readTree(res.getBody());
                    return new Result(res.getStatusCode().value(), json.has("id") ? json.get("id").asText() : null);
                });
    }

    private record Result(int status, String caseId) {
    }
}
