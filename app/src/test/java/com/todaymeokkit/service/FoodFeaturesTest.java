package com.todaymeokkit.service;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FoodFeaturesTest {
    @Test
    void normalizedInfluenceAndEmptySelection() {
        assertEquals(1.0, FoodFeatures.overlap(Set.of("rice"), Set.of("rice")));
        assertEquals(1.0, FoodFeatures.overlap(Set.of("rice", "warm"), Set.of("rice", "warm")));
        assertEquals(0.5, FoodFeatures.overlap(Set.of("rice", "warm"), Set.of("rice")));
        assertEquals(0.0, FoodFeatures.overlap(Set.of(), Set.of("rice")));
    }

    @Test
    void jaccardAndData() throws Exception {
        assertEquals(1.0 / 3, FoodFeatures.similarity(Set.of("rice", "warm"), Set.of("rice", "light")), 0.00001);
        assertEquals(0.0, FoodFeatures.similarity(Set.of(), Set.of()));
        FoodFeatures features = new FoodFeatures();
        assertTrue(features.all().size() >= 100);
        assertNotNull(features.find("김치찌개"));
        assertTrue(features.all().stream().allMatch(f -> !f.tags().isEmpty()));
    }
}
