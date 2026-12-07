package com.atlas.assist.util;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MaskingTest {

    @Test
    void keepsOnlyTheLastFourCharacters() {
        assertThat(Masking.maskTail("ACC-KE-1001")).isEqualTo("*******1001");
        assertThat(Masking.maskTail("+254700000101")).isEqualTo("*********0101");
    }

    @Test
    void neverRevealsMoreThanHalfOfAShortValue() {
        assertThat(Masking.maskTail("1234")).isEqualTo("**34");
    }

    @Test
    void handlesNullAndEmpty() {
        assertThat(Masking.maskTail(null)).isNull();
        assertThat(Masking.maskTail("")).isEmpty();
    }
}
