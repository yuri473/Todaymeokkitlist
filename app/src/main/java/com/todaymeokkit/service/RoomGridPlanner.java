package com.todaymeokkit.service;

import com.todaymeokkit.catalog.CatalogQuery;
import com.todaymeokkit.catalog.CatalogQuery.GridFamily;
import com.todaymeokkit.catalog.CatalogSnapshot.Family;
import com.todaymeokkit.catalog.CatalogSnapshot.Menu;
import com.todaymeokkit.catalog.DisplayCategory;
import java.util.*;

/**
 * 방 하나의 기본 그리드를 정한다 (명세 §6.4, §6.5, CONTRACT §3.3). 저장은 하지 않는 순수 계산이다.
 *
 * <ol>
 *   <li>대분류마다 고정 계열 3개를 먼저 넣는다(제외된 계열은 빼고 다른 계열로 채운다).</li>
 *   <li>남은 칸은 지금까지 가장 적게 나온 내부 유형(selection_type)의 계열 중에서 균등 랜덤으로 하나씩 고른다.
 *       아직 없는 유형이 먼저 채워지고, 그다음에도 유형이 고르게 섞인다. 같은 노출 그룹은 최대 2개.</li>
 *   <li>계열마다 기본 노출 세부 메뉴 하나를 variant_weight 가중 랜덤으로 고른다.</li>
 * </ol>
 * 후보가 모자라면 있는 만큼만 돌려준다(가짜·중복 카드로 12칸을 채우지 않는다).
 */
public final class RoomGridPlanner {
    public static final int SLOTS_PER_CATEGORY = 12;
    public static final int EXPOSURE_GROUP_LIMIT = 2;

    /** 카드 한 장. slot은 대분류 안 1부터. options는 펼치기 후보(펼침 계열이 아니면 빈 목록). */
    public record Card(DisplayCategory category, int slot, Family family, Menu menu, List<Menu> options) {
        public boolean expandable() { return !options.isEmpty(); }
    }

    private RoomGridPlanner() {}

    /**
     * 같은 random이면 같은 결과다. excludedFamilies: 이 방 기본 그리드에 넣지 않을 계열
     * (모임 방의 '지난번 선택했던 메뉴'와 같은 계열, 명세 §8).
     */
    public static List<Card> plan(CatalogQuery catalog, Random random, Set<String> excludedFamilies) {
        List<Card> cards = new ArrayList<>();
        for (DisplayCategory category : DisplayCategory.values()) {
            List<GridFamily> chosen = chooseFamilies(catalog.gridCandidates(category), random, excludedFamilies);
            int slot = 1;
            for (GridFamily g : chosen) {
                cards.add(new Card(category, slot++, g.family(), pickVariant(g.variants(), random),
                        catalog.expandOptions(g.family().familyKey())));
            }
        }
        return cards;
    }

    static List<GridFamily> chooseFamilies(List<GridFamily> candidates, Random random, Set<String> excluded) {
        List<GridFamily> chosen = new ArrayList<>();
        List<GridFamily> pool = new ArrayList<>();
        for (GridFamily g : candidates) {
            if (excluded.contains(g.family().familyKey())) continue;
            if (g.family().fixed()) chosen.add(g);
            else pool.add(g);
        }
        while (chosen.size() < SLOTS_PER_CATEGORY) {
            List<GridFamily> open = pool.stream().filter(g -> groupHasRoom(chosen, g.family())).toList();
            if (open.isEmpty()) break;
            int fewest = open.stream().mapToInt(g -> typeCount(chosen, g.family())).min().orElseThrow();
            List<GridFamily> balanced = open.stream().filter(g -> typeCount(chosen, g.family()) == fewest).toList();
            GridFamily pick = balanced.get(random.nextInt(balanced.size()));
            chosen.add(pick);
            pool.remove(pick);
        }
        return chosen;
    }

    private static boolean groupHasRoom(List<GridFamily> chosen, Family family) {
        String group = family.exposureGroup();
        if (group == null || group.isBlank()) return true;
        return chosen.stream().filter(g -> group.equals(g.family().exposureGroup())).count() < EXPOSURE_GROUP_LIMIT;
    }

    private static int typeCount(List<GridFamily> chosen, Family family) {
        return (int) chosen.stream().filter(g -> Objects.equals(g.family().selectionType(), family.selectionType())).count();
    }

    static Menu pickVariant(List<Menu> variants, Random random) {
        int total = variants.stream().mapToInt(Menu::variantWeight).sum();
        int ticket = random.nextInt(total);
        for (Menu m : variants) {
            ticket -= m.variantWeight();
            if (ticket < 0) return m;
        }
        throw new IllegalStateException("variant weights changed during pick");
    }

    /** 방 단위 해시 시드 (CONTRACT §3.3): 같은 방 코드·카탈로그 버전이면 같은 그리드. */
    public static long seed(String roomCode, String catalogVersion) {
        long h = 1125899906842597L;
        for (char c : (roomCode + "|" + catalogVersion).toCharArray()) h = 31 * h + c;
        return h;
    }
}
