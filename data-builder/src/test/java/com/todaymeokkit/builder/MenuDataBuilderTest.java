package com.todaymeokkit.builder;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MenuDataBuilderTest {
    @Test
    void parsesRequiredOptions() {
        var o = MenuDataBuilder.parse(new String[]{"--input", "a.csv", "--rules", "r", "--output-dir", "o", "--apply"});
        assertEquals("a.csv", o.input().toString());
        assertTrue(o.apply());
    }

    @Test
    void missingOptionIsInputError() {
        assertEquals(MenuDataBuilder.EXIT_INPUT, MenuDataBuilder.run(new String[]{"--input", "a.csv"}));
    }
}
