package com.todaymeokkit.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.todaymeokkit.catalog.CatalogQuery;
import com.todaymeokkit.catalog.CatalogSnapshot.Family;
import com.todaymeokkit.catalog.CatalogSnapshot.Menu;
import com.todaymeokkit.catalog.DisplayCategory;
import com.todaymeokkit.catalog.SnapshotCatalogQuery;
import com.todaymeokkit.catalog.TsvCatalogReader;
import com.todaymeokkit.service.RoomGridPlanner.Card;
import java.util.*;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * 기본 그리드 규칙 (명세 §6.4, §6.5)을 정본 카탈로그 v0.3.1로 검사한다. DB 없음.
 * 랜덤 규칙은 시드 200개로 돌려서 모든 경우에 성립해야 하는 성질만 확인한다.
 */
class RoomGridPlannerTest {
    private static final CatalogQuery CATALOG = new SnapshotCatalogQuery(TsvCatalogReader.fromClasspath("catalog"));
    private static final int SEEDS = 200;

    private static List<Card> plan(long seed) {
        return RoomGridPlanner.plan(CATALOG, new Random(seed), Set.of());
    }

    private static Map<DisplayCategory, List<Card>> byCategory(List<Card> cards) {
        return cards.stream().collect(Collectors.groupingBy(Card::category, () -> new EnumMap<>(DisplayCategory.class),
                Collectors.toList()));
    }

    @Test
    void fillsSpecMaximumPerCategory() {
        // CATALOG_REVIEW v0.3.1: 한식·중식·일식·양식·기타 12, 분식 7, 치킨·버거 6 (전체 73)
        Map<DisplayCategory, Integer> expected = Map.of(DisplayCategory.KOREAN, 12, DisplayCategory.CHINESE, 12,
                DisplayCategory.JAPANESE, 12, DisplayCategory.WESTERN, 12, DisplayCategory.BUNSIK, 7,
                DisplayCategory.CHICKEN_BURGER, 6, DisplayCategory.OTHER, 12);
        for (long seed = 0; seed < SEEDS; seed++) {
            Map<DisplayCategory, List<Card>> grid = byCategory(plan(seed));
            for (DisplayCategory c : DisplayCategory.values()) {
                assertThat(grid.get(c)).as("seed %d %s", seed, c).hasSize(expected.get(c));
                assertThat(grid.get(c)).extracting(Card::slot)
                        .containsExactlyElementsOf(java.util.stream.IntStream.rangeClosed(1, expected.get(c)).boxed().toList());
            }
        }
    }

    @Test
    void fixedFamiliesComeFirst() {
        for (long seed = 0; seed < SEEDS; seed++) {
            for (var entry : byCategory(plan(seed)).entrySet()) {
                List<String> fixed = CATALOG.fixedFamilies(entry.getKey()).stream().map(Family::familyKey).toList();
                assertThat(fixed).hasSize(3);
                assertThat(entry.getValue().subList(0, 3)).extracting(c -> c.family().familyKey())
                        .containsExactlyElementsOf(fixed);
            }
        }
    }

    @Test
    void familyOnceAndExposureGroupAtMostTwo() {
        for (long seed = 0; seed < SEEDS; seed++) {
            List<Card> cards = plan(seed);
            assertThat(cards).extracting(c -> c.family().familyKey()).doesNotHaveDuplicates();
            Map<String, Long> groups = cards.stream().filter(c -> !c.family().exposureGroup().isBlank())
                    .collect(Collectors.groupingBy(c -> c.family().exposureGroup(), Collectors.counting()));
            assertThat(groups.values()).allMatch(n -> n <= RoomGridPlanner.EXPOSURE_GROUP_LIMIT);
        }
    }

    @Test
    void cardIsGridVariantOfItsFamily() {
        for (long seed = 0; seed < SEEDS; seed++) {
            for (Card c : plan(seed)) {
                assertThat(c.menu().familyKey()).isEqualTo(c.family().familyKey());
                assertThat(c.menu().active() && c.menu().gridEligible() && c.menu().variantWeight() > 0).isTrue();
                assertThat(c.family().displayCategory()).isEqualTo(c.category());
            }
        }
    }

    @Test
    void missingSelectionTypesComeFirst() {
        // 남은 칸에 들어간 계열마다: 그 시점에 더 적게 나온 유형이 남아 있었다면 그 유형을 골랐어야 한다.
        for (long seed = 0; seed < SEEDS; seed++) {
            for (var entry : byCategory(plan(seed)).entrySet()) {
                List<Card> cards = entry.getValue();
                Set<String> available = CATALOG.gridFamilies(entry.getKey()).stream()
                        .map(Family::selectionType).collect(Collectors.toSet());
                Set<String> shown = cards.stream().map(c -> c.family().selectionType()).collect(Collectors.toSet());
                if (cards.size() == RoomGridPlanner.SLOTS_PER_CATEGORY && available.size() <= cards.size()) {
                    assertThat(shown).as("seed %d %s", seed, entry.getKey()).isEqualTo(available);
                }
            }
        }
    }

    @Test
    void variantFollowsWeights() {
        // 치킨: 후라이드 5, 양념 5, 간장 3 → 13번 중 각각 5/13, 5/13, 3/13
        List<Menu> chicken = CATALOG.gridVariants("chicken");
        Map<String, Integer> counts = new HashMap<>();
        Random random = new Random(7);
        int draws = 13_000;
        for (int i = 0; i < draws; i++) counts.merge(RoomGridPlanner.pickVariant(chicken, random).nameKo(), 1, Integer::sum);
        assertThat(counts.get("후라이드치킨") / (double) draws).isCloseTo(5 / 13.0, org.assertj.core.data.Offset.offset(0.02));
        assertThat(counts.get("간장치킨") / (double) draws).isCloseTo(3 / 13.0, org.assertj.core.data.Offset.offset(0.02));
    }

    @Test
    void onlySixFamiliesExpandAndIncludeTheCard() {
        Set<String> expandable = new TreeSet<>();
        for (long seed = 0; seed < SEEDS; seed++) {
            for (Card c : plan(seed)) {
                if (!c.expandable()) continue;
                expandable.add(c.family().familyKey());
                assertThat(c.options()).extracting(Menu::canonicalKey).contains(c.menu().canonicalKey());
            }
        }
        assertThat(expandable).containsExactlyInAnyOrder("jjimdak", "pasta", "pizza", "tteokbokki", "chicken", "burger");
        assertThat(CATALOG.expandOptions("pasta")).extracting(Menu::nameKo)
                .containsExactly("토마토파스타", "크림파스타", "로제파스타", "까르보나라");
    }

    @Test
    void sameSeedSameGrid() {
        long a = RoomGridPlanner.seed("ROOMCODE0000AAAA", CATALOG.version());
        assertThat(names(plan(a))).isEqualTo(names(plan(a)));
        Set<List<String>> distinct = new HashSet<>();
        for (int i = 0; i < 20; i++) distinct.add(names(plan(RoomGridPlanner.seed("ROOM" + i, CATALOG.version()))));
        assertThat(distinct.size()).isGreaterThan(1);
    }

    @Test
    void excludedFamiliesAreReplaced() {
        // 모임 방 상단과 같은 계열 (명세 §8). 고정 계열이어도 빠지고 다른 계열이 들어간다.
        List<Card> cards = RoomGridPlanner.plan(CATALOG, new Random(1), Set.of("tonkatsu", "sushi"));
        List<Card> japanese = byCategory(cards).get(DisplayCategory.JAPANESE);
        assertThat(japanese).extracting(c -> c.family().familyKey()).doesNotContain("tonkatsu", "sushi");
        assertThat(japanese).hasSize(12);
    }

    private static List<String> names(List<Card> cards) {
        return cards.stream().map(c -> c.menu().canonicalKey()).toList();
    }
}
