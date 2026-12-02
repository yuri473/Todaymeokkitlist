package com.todaymeokkit.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TextRulesTest {
    @Test
    void trimsAndChecksLengthInCodePoints() {
        assertThat(TextRules.clean("  민지 ", 2, 20)).isEqualTo("민지");
        assertThat(TextRules.clean("민", 2, 20)).isNull();
        assertThat(TextRules.clean("😀😀", 2, 2)).isEqualTo("😀😀"); // 서로게이트 쌍도 1글자
        assertThat(TextRules.clean("가".repeat(21), 2, 20)).isNull();
    }

    @Test
    void rejectsControlAndFormatCharacters() {
        assertThat(TextRules.clean("ab\ncd", 2, 20)).isNull();
        assertThat(TextRules.clean("ab‮cd", 2, 20)).isNull(); // RTL override
        assertThat(TextRules.clean(null, 2, 20)).isNull();
    }
}
