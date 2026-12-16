package com.todaymeokkit.service;

import com.todaymeokkit.catalog.CatalogQuery;
import java.util.*;

/**
 * 최초 판정 (명세 §9.2). 세부 메뉴 적격성을 먼저 가린 뒤, 살아남은 메뉴만 계열로 묶어 순점수를 낸다.
 * <ol>
 *   <li>메뉴별 제안자 P, 일반 불호자 D, 절대 제외자 X. S = |P| − |D|. X가 하나라도 있거나 S &lt; 0이면 탈락, 0점은 유효.</li>
 *   <li>유효 메뉴만 같은 계열(family_key)로 묶는다. 계열이 없는 메뉴(직접 추가·CSV 미매핑)는 그 메뉴 혼자 한 계열.</li>
 *   <li>계열 지지 U = 유효 메뉴 제안자의 합집합(한 사람은 한 번). 계열 불호 B = 유효 메뉴 모두를 일반 불호로 고른 사람(교집합).</li>
 *   <li>F = |U| − |B|. 최고 F 계열이 하나면 단독, 여럿이면 공동 후보(§9.3).</li>
 * </ol>
 * 미응답·미선택은 지지나 불호로 추정하지 않는다. 순수 계산이라 DB 없이 검증할 수 있다.
 */
public final class FamilyTally {
    private FamilyTally() {}

    /** 계열이 없는 메뉴(직접 추가·CSV 미매핑)의 단독 계열 키 (CONTRACT §3.5): 접두어 + room_menu.name_key. */
    public static String soloKey(String nameKey) {
        return CatalogQuery.CUSTOM_FAMILY_PREFIX + nameKey;
    }

    /** nameKey: room_menu.name_key (방 안에서 유일). 단독 계열 키에 쓴다. */
    public record Candidate(Long menuId, String familyKey, String nameKey) {
        public String key() {
            return familyKey == null || familyKey.isBlank() ? soloKey(nameKey) : familyKey;
        }
    }

    public record MenuScore(Long menuId, String familyKey, int suggested, int disliked, int excluded) {
        public int score() { return suggested - disliked; }
        public boolean valid() { return excluded == 0 && score() >= 0; }
    }

    /**
     * @param menuIds 유효 세부 메뉴 (후보 순서)
     * @param representative 대표 메뉴: 유효 메뉴 중 S가 가장 높은 것, 같으면 후보 순서가 앞선 것
     */
    public record FamilyScore(String key, List<Long> menuIds, Long representative, int support, int dislike) {
        public int net() { return support - dislike; }
        public boolean single() { return menuIds.size() == 1; }
    }

    /** @param families 유효 메뉴가 있는 계열 (처음 등장한 후보 순서), @param top 최고 F 계열 (같은 순서) */
    public record Result(List<MenuScore> menus, List<FamilyScore> families, List<FamilyScore> top) {
        public List<Long> validMenuIds() {
            return menus.stream().filter(MenuScore::valid).map(MenuScore::menuId).toList();
        }
    }

    /**
     * @param candidates 2차 후보 (방 메뉴 순서)
     * @param suggesters 메뉴 → 제안한 참가자 ID
     * @param dislikers  메뉴 → 일반 불호(절대 제외가 아닌) 참가자 ID
     * @param excluders  메뉴 → 절대 제외 참가자 ID
     */
    public static Result tally(List<Candidate> candidates, Map<Long, Set<Long>> suggesters,
                               Map<Long, Set<Long>> dislikers, Map<Long, Set<Long>> excluders) {
        List<MenuScore> menus = new ArrayList<>();
        Map<String, List<MenuScore>> validByFamily = new LinkedHashMap<>();
        for (Candidate c : candidates) {
            MenuScore s = new MenuScore(c.menuId(), c.key(),
                    get(suggesters, c.menuId()).size(), get(dislikers, c.menuId()).size(), get(excluders, c.menuId()).size());
            menus.add(s);
            if (s.valid()) validByFamily.computeIfAbsent(c.key(), k -> new ArrayList<>()).add(s);
        }

        List<FamilyScore> families = new ArrayList<>();
        for (Map.Entry<String, List<MenuScore>> e : validByFamily.entrySet()) {
            Set<Long> support = new HashSet<>();
            Set<Long> dislike = null;
            MenuScore best = null;
            for (MenuScore m : e.getValue()) {
                support.addAll(get(suggesters, m.menuId()));
                Set<Long> d = get(dislikers, m.menuId());
                if (dislike == null) dislike = new HashSet<>(d);
                else dislike.retainAll(d);
                if (best == null || m.score() > best.score()) best = m;
            }
            families.add(new FamilyScore(e.getKey(), e.getValue().stream().map(MenuScore::menuId).toList(),
                    best.menuId(), support.size(), dislike.size()));
        }

        int topNet = families.stream().mapToInt(FamilyScore::net).max().orElse(Integer.MIN_VALUE);
        List<FamilyScore> top = families.stream().filter(f -> f.net() == topNet).toList();
        return new Result(menus, families, top);
    }

    private static Set<Long> get(Map<Long, Set<Long>> map, Long id) {
        return map.getOrDefault(id, Set.of());
    }
}
