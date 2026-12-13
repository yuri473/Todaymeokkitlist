package com.todaymeokkit.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

/** 최종 수용 판정 (명세 §10.6 표, 참조 flow.acceptance와 run_integration의 검사). */
class AcceptanceTest {
    // 후보 순서는 추천 카드 순서. 이름은 일부러 카드 순서와 다르게 둔다.
    static final List<Long> CARDS = List.of(1L, 2L, 3L, 4L);
    static final Map<Long, String> NAMES = Map.of(1L, "우동", 2L, "규동", 3L, "돈가스", 4L, "라멘");

    static Acceptance.Result decide(Map<Long, List<Long>> votes, int n) {
        return Acceptance.decide(CARDS, votes, n, NAMES::get, String::valueOf);
    }

    @Test
    void unanimousKeepsFirstTwoByName() {
        var r = decide(Map.of(10L, List.of(1L, 2L, 3L), 11L, List.of(1L, 2L, 3L)), 2);
        assertEquals(Acceptance.Status.UNANIMOUS, r.status());
        assertEquals(List.of(2L, 3L), r.selected());          // 규동, 돈가스 (가나다순 앞 2개)
        assertEquals(Map.of(1L, 2, 2L, 2, 3L, 2, 4L, 0), r.counts());
    }

    @Test
    void singleUnanimousWinsOverPartials() {
        var r = decide(Map.of(10L, List.of(1L, 4L), 11L, List.of(1L), 12L, List.of(1L, 2L)), 3);
        assertEquals(Acceptance.Status.UNANIMOUS, r.status());
        assertEquals(List.of(1L), r.selected());
    }

    @Test
    void partialTakesTopTwoWithNameTieBreak() {
        // N=5인데 셋만 규동을 고르면 3/5 부분 수용. 무응답은 수용이 아니다.
        var r = decide(Map.of(10L, List.of(2L, 4L), 11L, List.of(2L, 1L), 12L, List.of(2L, 4L, 1L)), 5);
        assertEquals(Acceptance.Status.PARTIAL, r.status());
        assertEquals(List.of(2L, 4L), r.selected());          // 규동 3, 그다음 2표 동률 라멘·우동 중 라멘
        assertEquals(3, r.submitted());
        assertEquals(5, r.members());
    }

    @Test
    void onePositiveCandidateIsPartialSingle() {
        var r = decide(Map.of(10L, List.of(4L), 11L, List.of()), 2);
        assertEquals(Acceptance.Status.PARTIAL, r.status());
        assertEquals(List.of(4L), r.selected());
    }

    @Test
    void allZeroOrNoSubmissionIsUndecided() {
        assertEquals(Acceptance.Status.FAILED, decide(Map.of(10L, List.of(), 11L, List.of()), 2).status());
        var none = decide(Map.of(), 2);
        assertEquals(Acceptance.Status.FAILED, none.status());
        assertTrue(none.selected().isEmpty());
    }

    @Test
    void forgedIdsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> decide(Map.of(10L, List.of(99L)), 2));
        assertThrows(IllegalArgumentException.class, () -> decide(Map.of(10L, List.of(1L, 1L)), 2));
    }
}
