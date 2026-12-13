package com.todaymeokkit.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

/** 모임 방 직전 상위 최대 3개의 순위 규칙 (명세 §8). */
class GroupTopTest {
    static GroupTop.Entry e(Long id, String name, String family, int score) {
        return new GroupTop.Entry(id, name, family, score, false);
    }

    @Test
    void sameFamilyKeepsBestVariantAndFillsFromOtherFamilies() {
        // 명세 예: 치즈돈가스5, 등심돈가스4, 마라탕3, 육회비빔밥2 → 치즈돈가스·마라탕·육회비빔밥
        var top = GroupTop.rank(List.of(e(1L, "치즈돈가스", "tonkatsu", 5), e(2L, "등심돈가스", "tonkatsu", 4),
                e(3L, "마라탕", "malatang", 3), e(4L, "육회비빔밥", "yukhoe", 2)), false);
        assertEquals(List.of(1L, 3L, 4L), top);
    }

    @Test
    void absoluteExclusionIsDroppedAndNegativeScoresFill() {
        var top = GroupTop.rank(List.of(e(1L, "김치찌개", "a", 2),
                new GroupTop.Entry(2L, "마라탕", "b", 1, true),
                e(3L, "라멘", "c", -1), e(4L, "규동", "d", -1)), false);
        assertEquals(List.of(1L, 4L, 3L), top);                // 동률은 가나다순 (규동 < 라멘)
    }

    @Test
    void acceptanceAllZeroIsSkippedButPartialFillsWithZeros() {
        assertEquals(List.of(), GroupTop.rank(List.of(e(1L, "a", "a", 0), e(2L, "b", "b", 0)), true));
        assertEquals(List.of(2L, 1L, 3L), GroupTop.rank(List.of(e(1L, "나", "a", 0), e(2L, "다", "b", 1), e(3L, "라", "c", 0)), true));
    }

    @Test
    void menusWithoutFamilyStandAlone() {
        assertEquals(List.of(1L, 2L), GroupTop.rank(List.of(e(1L, "우리집찌개", null, 2), e(2L, "엄마표찌개", null, 1)), false));
    }
}
