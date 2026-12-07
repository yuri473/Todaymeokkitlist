package com.todaymeokkit.builder;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PipelineTest {
    @TempDir Path tmp;
    Rules rules;

    @BeforeEach
    void load() throws Exception {
        rules = Rules.load(Fixtures.rules(tmp.resolve("rules")));
    }

    private Pipeline.Menu menu(Pipeline.Result r, String key) {
        return r.menus.stream().filter(m -> m.canonicalKey().equals(key)).findFirst().orElse(null);
    }

    @Test
    void representativeNameGroupsProviderVariants() {
        var r = Pipeline.run(Fixtures.inputs("D3", "김치찌개_참치", "D1", "김치찌개_햄", "D2", "김치찌개"), rules);
        assertEquals(1, r.menus.size());
        Pipeline.Menu m = menu(r, "김치찌개");
        assertEquals("김치찌개", m.name());
        assertEquals("D1", m.representativeSourceId()); // source_id 사전순 첫 행
        assertEquals(List.of("D1", "D2", "D3"), m.sourceIds());
        assertEquals(2, r.merged);
        assertTrue(r.invariantHolds());
    }

    @Test
    void aliasAndSpaceOnlyDifferencesMergeButModifiersDoNot() {
        var r = Pipeline.run(Fixtures.inputs("A", "돈까스", "B", "돈가스", "C", "치즈돈가스", "D", "김치 볶음밥", "E", "김치볶음밥"), rules);
        assertNotNull(menu(r, "돈가스"));
        assertEquals(2, menu(r, "돈가스").sourceIds().size());       // 별칭으로만 합침
        assertNotNull(menu(r, "치즈돈가스"));                          // 수식어 차이는 보존
        assertEquals(2, menu(r, "김치볶음밥").sourceIds().size());     // 공백만 다른 표기
        assertTrue(menu(r, "김치볶음밥").appAliasKeys().contains("김치 볶음밥"));
        // 치즈돈가스는 돈가스와 비슷한 이름으로 검수 참고에만 오른다
        assertTrue(r.similar.stream().anyMatch(s -> s.canonicalKey().equals("치즈돈가스")));
    }

    @Test
    void similarNamesAreNotMergedOnlyNoted() {
        var r = Pipeline.run(Fixtures.inputs("A", "김치찌개", "B", "참치김치찌개", "C", "치킨", "D", "후라이드치킨"), rules);
        assertNotNull(menu(r, "김치찌개"));
        assertNotNull(menu(r, "참치김치찌개"));
        assertTrue(r.similar.stream().anyMatch(s -> s.canonicalKey().equals("참치김치찌개")));
        // '후라이드치킨'은 분류 규칙(치킨 exact)에 맞지 않아 임의로 정하지 않고 보류
        assertTrue(r.held.stream().anyMatch(h -> h.canonicalKey().equals("후라이드치킨") && h.reason().equals("UNCLASSIFIED")));
    }

    @Test
    void exclusionsHoldsAndCategories() {
        var r = Pipeline.run(Fixtures.inputs(
                "1", "커피_아메리카노", "2", "케이크_딸기", "3", "시금치나물", "4", "쌀밥", "5", "칠리소스",
                "6", "닭볶음(닭갈비)", "7", "어묵국(어묵탕)", "8", "짜장피자", "9", "카레라이스", "10", "정체불명요리",
                "11", "닭튀김_후라이드", "12", "짜장밥"), rules);
        assertEquals(Map.of("BEVERAGE", 1, "DESSERT_BAKERY", 1, "SIDE_DISH", 1, "SINGLE_INGREDIENT", 1, "CONDIMENT", 1), r.excludedByReason);
        assertEquals("NAME_NEEDS_REVIEW", heldReason(r, "6"));     // 괄호 병기: 별칭 규칙 없음
        assertNotNull(menu(r, "어묵탕"));                           // 괄호 병기지만 별칭 규칙이 있음
        assertEquals("CATEGORY_CONFLICT", heldReason(r, "8"));     // 같은 priority 충돌
        assertEquals("OTHER", menu(r, "카레라이스").category());     // 검토 오버라이드
        assertEquals("override", menu(r, "카레라이스").categoryRule());
        assertEquals("UNCLASSIFIED", heldReason(r, "10"));         // 임의로 기타로 정하지 않음
        assertEquals("OTHER", menu(r, "치킨").category());          // 별칭 닭튀김→치킨
        assertEquals("CHINESE", menu(r, "짜장밥").category());      // priority 1(짜장)이 2(밥)보다 먼저
        assertTrue(r.invariantHolds());
        assertEquals(12, r.input);
    }

    @Test
    void deterministicRegardlessOfInputOrder() {
        List<Pipeline.Input> in = new ArrayList<>(Fixtures.inputs("D9", "김치찌개_참치", "D1", "김치찌개", "D5", "돈까스",
                "D2", "돈가스", "D3", "짜장밥", "D4", "커피"));
        String first = summary(Pipeline.run(in, rules));
        Collections.shuffle(in, new Random(7));
        assertEquals(first, summary(Pipeline.run(in, rules)));
    }

    private static String summary(Pipeline.Result r) {
        StringBuilder sb = new StringBuilder();
        r.menus.forEach(m -> sb.append(m).append('\n'));
        return sb.toString();
    }

    private static String heldReason(Pipeline.Result r, String id) {
        return r.held.stream().filter(h -> h.sourceId().equals(id)).map(Pipeline.Review::reason).findFirst().orElse(null);
    }
}
