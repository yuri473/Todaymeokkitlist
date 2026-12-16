package com.todaymeokkit.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.todaymeokkit.service.FamilyTally.Candidate;
import com.todaymeokkit.service.FamilyTally.FamilyScore;
import java.util.*;
import org.junit.jupiter.api.Test;

/** 최초 판정: 세부 메뉴 적격성 + 계열 순점수 (명세 §9.2). 참가자는 1L, 2L ... */
class FamilyTallyTest {
    private static final Long YANGNYEOM = 1L, FRIED = 2L, SOY = 3L, PIZZA = 4L;
    private static final List<Candidate> CHICKEN_PIZZA = List.of(
            new Candidate(YANGNYEOM, "chicken", "kYANGNYEOM"), new Candidate(FRIED, "chicken", "kFRIED"),
            new Candidate(SOY, "chicken", "kSOY"), new Candidate(PIZZA, "pizza", "kPIZZA"));

    private static Map<Long, Set<Long>> of(Object... pairs) {
        Map<Long, Set<Long>> m = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) {
            Set<Long> people = new HashSet<>();
            for (long p : (long[]) pairs[i + 1]) people.add(p);
            m.put((Long) pairs[i], people);
        }
        return m;
    }

    private static long[] p(long... ids) { return ids; }

    private static FamilyScore family(FamilyTally.Result r, String key) {
        return r.families().stream().filter(f -> f.key().equals(key)).findFirst().orElse(null);
    }

    @Test
    void specExampleChickenBeatsPizzaAndKeepsAllVariants() {
        // 양념치킨1(일반 불호1), 후라이드1, 간장치킨1, 피자2 — 전부 다른 참가자
        var r = FamilyTally.tally(CHICKEN_PIZZA,
                of(YANGNYEOM, p(1), FRIED, p(2), SOY, p(3), PIZZA, p(4, 5)),
                of(YANGNYEOM, p(6)), Map.of());
        assertThat(r.menus().get(0).score()).isZero();            // S = 0은 유효
        assertThat(r.validMenuIds()).containsExactly(YANGNYEOM, FRIED, SOY, PIZZA);
        FamilyScore chicken = family(r, "chicken");
        assertThat(chicken.net()).isEqualTo(3);
        assertThat(family(r, "pizza").net()).isEqualTo(2);
        assertThat(r.top()).extracting(FamilyScore::key).containsExactly("chicken");
        assertThat(chicken.menuIds()).containsExactly(YANGNYEOM, FRIED, SOY);
        assertThat(chicken.single()).isFalse();                   // 계열명으로 결정
        assertThat(chicken.representative()).isEqualTo(FRIED);   // 최고 S(1), 같으면 후보 순서
    }

    @Test
    void absoluteExclusionDropsMenuAndItsSupport() {
        // 양념치킨에 절대 제외가 들어가면 그 제안은 계열 지지에서 빠진다 → 치킨 2, 피자 2 동점
        var r = FamilyTally.tally(CHICKEN_PIZZA,
                of(YANGNYEOM, p(1), FRIED, p(2), SOY, p(3), PIZZA, p(4, 5)),
                Map.of(), of(YANGNYEOM, p(6)));
        assertThat(r.validMenuIds()).doesNotContain(YANGNYEOM);
        assertThat(family(r, "chicken").support()).isEqualTo(2);
        assertThat(r.top()).extracting(FamilyScore::key).containsExactly("chicken", "pizza");
    }

    @Test
    void negativeScoreDropsMenuButZeroStays() {
        var r = FamilyTally.tally(List.of(new Candidate(FRIED, "chicken", "kFRIED"), new Candidate(PIZZA, "pizza", "kPIZZA")),
                of(FRIED, p(1), PIZZA, p(2)),
                of(FRIED, p(3, 4), PIZZA, p(3)), Map.of());
        assertThat(r.validMenuIds()).containsExactly(PIZZA);      // 후라이드 -1 탈락, 피자 0 유효
        assertThat(r.top()).extracting(FamilyScore::key).containsExactly("pizza");
        assertThat(r.top().get(0).net()).isZero();
    }

    @Test
    void onePersonCountsOnceAcrossVariants() {
        var r = FamilyTally.tally(CHICKEN_PIZZA,
                of(YANGNYEOM, p(1), FRIED, p(1), SOY, p(1), PIZZA, p(2, 3)),
                Map.of(), Map.of());
        assertThat(family(r, "chicken").support()).isEqualTo(1);
        assertThat(r.top()).extracting(FamilyScore::key).containsExactly("pizza");
    }

    @Test
    void familyDislikeIsIntersectionOfValidVariants() {
        // 3번은 양념·후라이드만 불호(간장은 아님) → 계열 불호 아님. 4번은 세 개 모두 불호 → 계열 불호 1
        var r = FamilyTally.tally(CHICKEN_PIZZA,
                of(YANGNYEOM, p(1), FRIED, p(1, 2), SOY, p(2), PIZZA, p(5)),
                of(YANGNYEOM, p(3, 4), FRIED, p(3, 4), SOY, p(4)), Map.of());
        // 양념 S = 1 − 2 < 0 → 탈락. 남은 후라이드·간장 둘 다 불호인 사람은 4번뿐
        assertThat(r.validMenuIds()).containsExactly(FRIED, SOY, PIZZA);
        FamilyScore chicken = family(r, "chicken");
        assertThat(chicken.support()).isEqualTo(2);               // 양념 제안(1번)은 탈락 메뉴라 빠지고 1, 2번
        assertThat(chicken.dislike()).isEqualTo(1);
        assertThat(chicken.net()).isEqualTo(1);
    }

    @Test
    void unmappedMenusAreTheirOwnFamily() {
        var r = FamilyTally.tally(List.of(new Candidate(10L, null, "완탕"), new Candidate(11L, " ", "우리동네마라샹궈")),
                of(10L, p(1), 11L, p(2)), Map.of(), Map.of());
        assertThat(r.families()).extracting(FamilyScore::key).containsExactly("custom:완탕", "custom:우리동네마라샹궈");
        assertThat(r.top()).hasSize(2).allMatch(FamilyScore::single);
    }

    @Test
    void nothingValidMeansFailure() {
        // 후보는 항상 누군가 제안한 메뉴의 합집합이다
        var r = FamilyTally.tally(List.of(new Candidate(PIZZA, "pizza", "kPIZZA")), of(PIZZA, p(1)), Map.of(), of(PIZZA, p(2)));
        assertThat(r.families()).isEmpty();
        assertThat(r.top()).isEmpty();
    }

    /** (PreferenceTallyTest에서 옮김) 공동 최고는 후보 순서를 그대로 유지한다. */
    @Test
    void tiedTopKeepsCandidateOrder() {
        var r = FamilyTally.tally(List.of(new Candidate(3L, null, "c"), new Candidate(1L, null, "a"), new Candidate(2L, null, "b")),
                of(1L, p(1, 2), 2L, p(3), 3L, p(4, 5)), Map.of(), Map.of());
        assertThat(r.top()).extracting(FamilyScore::representative).containsExactly(3L, 1L);
    }
}
