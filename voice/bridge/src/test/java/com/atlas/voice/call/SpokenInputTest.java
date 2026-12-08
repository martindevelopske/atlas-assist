package com.atlas.voice.call;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SpokenInputTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "ACC-KE-1001                                   | ACC-KE-1001",
            "acc-ke-1001                                   | ACC-KE-1001",
            "acc dash ke dash one zero zero one            | ACC-KE-1001",
            "A C C - K E - 1 0 0 1                         | ACC-KE-1001",
            "pay hyphen notoken hyphen oh oh two           | PAY-NOTOKEN-002",
            "PAY_APPLIED_001                               | PAY-APPLIED-001",
            "-ACC--KE-1001-                                | ACC-KE-1001",
    })
    void normalizesWhatWasHeard(String heard, String expected) {
        assertThat(SpokenInput.normalize(heard)).isEqualTo(expected);
    }

    @Test
    void validatesWithTheApiPatterns() {
        assertThat(SpokenInput.isAccountNumber("ACC-KE-1001")).isTrue();
        assertThat(SpokenInput.isAccountNumber("AC")).isFalse();
        assertThat(SpokenInput.isAccountNumber("ACC/KE/1001")).isFalse();
        assertThat(SpokenInput.isPaymentReference("PAY-NOTOKEN-002")).isTrue();
        assertThat(SpokenInput.isPaymentReference("")).isFalse();
    }

    @Test
    void masksForLogs() {
        assertThat(SpokenInput.mask("ACC-KE-1001")).isEqualTo("*******1001");
        assertThat(SpokenInput.mask("ABC")).isEqualTo("**C");
    }
}
