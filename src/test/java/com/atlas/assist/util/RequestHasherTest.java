package com.atlas.assist.util;

import com.atlas.assist.dto.request.CreateSupportCaseRequest;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class RequestHasherTest {

    private final UUID investigation = UUID.fromString("7f1c3f4e-2a51-4f0e-9a43-2b8c9a9b1d10");

    @Test
    void sameRequestGivesTheSameHash() {
        assertThat(RequestHasher.hash(new CreateSupportCaseRequest(investigation, "notes")))
                .isEqualTo(RequestHasher.hash(new CreateSupportCaseRequest(investigation, "  notes\n")))
                .hasSize(64);
    }

    @Test
    void anyChangeGivesADifferentHash() {
        String original = RequestHasher.hash(new CreateSupportCaseRequest(investigation, "notes"));

        assertThat(RequestHasher.hash(new CreateSupportCaseRequest(investigation, "other notes"))).isNotEqualTo(original);
        assertThat(RequestHasher.hash(new CreateSupportCaseRequest(UUID.randomUUID(), "notes"))).isNotEqualTo(original);
    }
}
