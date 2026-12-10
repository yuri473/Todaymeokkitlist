package com.todaymeokkit.service;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PreferenceTallyTest {
    @Test
    void absoluteExclusionOverridesSupport() {
        var result = Tally.preferences(List.of(1L, 2L), Map.of(1L, 4, 2L, 1),
                Map.of(1L, Map.of("CANNOT_EAT", List.of("A"))));
        assertEquals(List.of(2L), result.winners());
    }

    @Test
    void zeroCountsButNegativeDoesNot() {
        var result = Tally.preferences(List.of(1L, 2L), Map.of(1L, 1, 2L, 1),
                Map.of(1L, Map.of("PREFERENCE", List.of("A")),
                       2L, Map.of("PREFERENCE", List.of("A", "B"))));
        assertEquals(List.of(1L), result.winners());
        assertTrue(Tally.preferences(List.of(2L), Map.of(2L, 1),
                Map.of(2L, Map.of("PREFERENCE", List.of("A", "B")))).winners().isEmpty());
    }

    @Test
    void tiedHighestKeepsStableCandidateOrder() {
        assertEquals(List.of(3L, 1L), Tally.preferences(List.of(3L, 1L, 2L),
                Map.of(1L, 2, 2L, 1, 3L, 2), Map.of()).winners());
    }
}
