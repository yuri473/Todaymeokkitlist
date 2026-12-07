package com.todaymeokkit.builder;

import java.util.*;

/**
 * 정제 파이프라인 (명세 §10-2~5). 입력 행과 규칙만으로 결과가 정해진다(결정론적).
 *
 * <ol>
 *   <li>대표명 추출: 원천 식품명이 '대표명_세부명' 형식이면 제공기관이 정한 대표명(첫 '_' 앞)을 메뉴로 본다.
 *       ('김치찌개_참치' → 김치찌개, '버거_휠렛버거' → 버거). '_'가 없는 이름은 그대로 하나의 메뉴 후보.</li>
 *   <li>정규화: NFKC·공백 압축, 비교 키는 소문자+공백 제거.</li>
 *   <li>별칭: aliases.csv에 명시한 표기만 정식 키로 바꾼다(한 단계).</li>
 *   <li>제외: exclude_rules.csv에 맞으면 제외(음료·디저트·제과·반찬·양념·단일 식재료).</li>
 *   <li>보류: 괄호·슬래시 병기 이름은 어느 쪽이 정식인지 정하지 않고 검수로 보낸다(별칭 규칙이 있으면 통과).</li>
 *   <li>그룹화: 같은 키는 한 메뉴로 합친다(병합 행 수 기록).</li>
 *   <li>분류: 검토 오버라이드 → 원천 분류 힌트(이 원천은 없음) → 키워드 규칙(priority 순, 같은 priority 충돌은 보류) → 미분류 보류.</li>
 *   <li>검증: 빈 이름·길이·분류값·키 중복.</li>
 *   <li>비슷한 이름 표시: 한 이름이 다른 이름의 앞·뒤에 통째로 들어 있으면(예: 김치찌개 / 참치김치찌개)
 *       합치지 않고 검수 참고로만 남긴다.</li>
 * </ol>
 * 불변식: 입력 행 = 제외 행 + 보류 행 + 출력 메뉴 수 + 병합된 추가 행.
 */
public final class Pipeline {

    public record Input(String sourceId, String rawName, String hint, int line) {}

    public enum Fate { OUTPUT, MERGED, EXCLUDED, HELD }

    /** 행마다 무엇을 했는지 (리포트·예시용). */
    public static final class Trace {
        public final Input in;
        public String representative, display, key, aliasTo, reason, detail, category, categoryRule;
        public Fate fate;
        public final List<String> steps = new ArrayList<>();
        Trace(Input in) { this.in = in; }
    }

    public record Menu(String canonicalKey, String name, String category, String categoryRule,
                       String representativeSourceId, List<String> sourceIds, SortedSet<String> appAliasKeys) {}

    public record Review(String sourceId, String rawName, String canonicalKey, String reason, String detail) {}

    public static final class Result {
        public final List<Trace> traces = new ArrayList<>();
        public final List<Menu> menus = new ArrayList<>();
        public final List<Review> held = new ArrayList<>();
        public final List<Review> similar = new ArrayList<>();
        public final Map<String, Integer> excludedByReason = new TreeMap<>();
        public final Map<String, Integer> heldByReason = new TreeMap<>();
        public final Map<String, Integer> ruleHits = new TreeMap<>();
        public final Map<String, Integer> categoryCounts = new TreeMap<>();
        public int input, excluded, heldRows, merged;

        public boolean invariantHolds() {
            return input == excluded + heldRows + menus.size() + merged;
        }
    }

    public static Result run(List<Input> rows, Rules rules) {
        Result r = new Result();
        r.input = rows.size();
        Map<String, List<Trace>> groups = new TreeMap<>();
        Map<String, String> aliasNames = new HashMap<>();
        for (Rules.Alias a : rules.aliases.values()) aliasNames.put(a.canonicalKey(), a.canonicalName());

        for (Input in : rows) {
            Trace t = new Trace(in);
            r.traces.add(t);
            String raw = in.rawName() == null ? "" : in.rawName();
            int us = raw.indexOf('_');
            t.representative = us >= 0 ? raw.substring(0, us) : raw;
            if (us >= 0) t.steps.add("대표명 추출: '" + Names.display(raw) + "' → '" + Names.display(t.representative) + "'");
            t.display = Names.display(t.representative);
            t.key = Names.key(t.representative);
            if (!t.display.equals(t.representative)) t.steps.add("표기 정리(NFKC·공백)");

            if (t.key.isEmpty()) { hold(r, t, "EMPTY_NAME", "대표명이 비어 있음"); continue; }

            Rules.Alias alias = rules.aliases.get(t.key);
            if (alias != null) {
                t.aliasTo = alias.canonicalKey();
                t.steps.add("별칭: '" + t.display + "' → '" + alias.canonicalName() + "'");
                hit(r, "alias:" + t.key);
                t.key = alias.canonicalKey();
            }

            Rules.Pattern ex = rules.excludes.stream().filter(p -> p.test(t.key)).findFirst().orElse(null);
            if (ex != null) {
                t.fate = Fate.EXCLUDED;
                t.reason = ex.value();
                t.detail = ex.id();
                t.steps.add("제외(" + ex.value() + ", 규칙 " + ex.id() + ")");
                r.excluded++;
                r.excludedByReason.merge(ex.value(), 1, Integer::sum);
                hit(r, "exclude:" + ex.id());
                continue;
            }
            if (alias == null && (t.display.contains("(") || t.display.contains(")") || t.display.contains("/"))) {
                hold(r, t, "NAME_NEEDS_REVIEW", "괄호·슬래시 병기 이름: 정식 표기를 정하지 않음");
                continue;
            }
            if (t.display.length() > 60 || t.key.length() > 120) {
                hold(r, t, "INVALID_NAME", "이름 길이 초과");
                continue;
            }
            groups.computeIfAbsent(t.key, k -> new ArrayList<>()).add(t);
        }

        // 분류와 출력
        for (Map.Entry<String, List<Trace>> e : groups.entrySet()) {
            String key = e.getKey();
            List<Trace> members = e.getValue();
            members.sort(Comparator.comparing(t -> t.in.sourceId()));
            String category = null, rule = null, holdReason = null, holdDetail = null;

            if (rules.overrides.containsKey(key)) {
                category = rules.overrides.get(key);
                rule = "override";
                hit(r, "override:" + key);
            } else {
                TreeMap<Integer, List<Rules.Pattern>> byPriority = new TreeMap<>();
                for (Rules.Pattern p : rules.categoryRules) byPriority.computeIfAbsent(p.priority(), k -> new ArrayList<>()).add(p);
                for (var level : byPriority.entrySet()) {
                    List<Rules.Pattern> matched = level.getValue().stream().filter(p -> p.test(key)).toList();
                    Set<String> cats = new TreeSet<>();
                    matched.forEach(p -> cats.add(p.value()));
                    if (cats.size() == 1) {
                        category = cats.iterator().next();
                        rule = "p" + level.getKey() + " " + matched.get(0).id();
                        matched.forEach(p -> hit(r, "category:" + p.id()));
                        break;
                    }
                    if (cats.size() > 1) {
                        holdReason = "CATEGORY_CONFLICT";
                        StringJoiner j = new StringJoiner(", ");
                        matched.forEach(p -> j.add(p.id() + "=" + p.value()));
                        holdDetail = "priority " + level.getKey() + " 규칙 충돌: " + j;
                        break;
                    }
                }
                if (category == null && holdReason == null) {
                    holdReason = "UNCLASSIFIED";
                    holdDetail = "분류 규칙에 맞지 않음(임의로 기타로 정하지 않음)";
                }
            }

            if (category == null) {
                for (Trace t : members) hold(r, t, holdReason, holdDetail);
                continue;
            }
            String name = aliasNames.getOrDefault(key, members.get(0).display);
            SortedSet<String> appKeys = new TreeSet<>();
            for (Trace t : members) {
                String appKey = t.display.toLowerCase(Locale.ROOT); // 앱 MenuKeys 형식(공백 1칸 유지)
                if (!appKey.equals(key)) appKeys.add(appKey);
            }
            List<String> ids = members.stream().map(t -> t.in.sourceId()).toList();
            r.menus.add(new Menu(key, name, category, rule, ids.get(0), ids, appKeys));
            r.categoryCounts.merge(category, 1, Integer::sum);
            for (int i = 0; i < members.size(); i++) {
                Trace t = members.get(i);
                t.category = category;
                t.categoryRule = rule;
                t.steps.add("분류 " + category + " (" + rule + ")");
                if (i == 0) {
                    t.fate = Fate.OUTPUT;
                    t.steps.add("메뉴 생성: " + name);
                } else {
                    t.fate = Fate.MERGED;
                    t.steps.add("같은 키 '" + key + "'로 병합 → " + name);
                    r.merged++;
                }
            }
        }

        // 비슷한 이름(자동 통합하지 않음)
        List<Menu> sorted = new ArrayList<>(r.menus);
        for (Menu a : sorted) {
            if (a.canonicalKey().length() < 3) continue;
            for (Menu b : sorted) {
                if (a == b || b.canonicalKey().length() <= a.canonicalKey().length()) continue;
                if (b.canonicalKey().startsWith(a.canonicalKey()) || b.canonicalKey().endsWith(a.canonicalKey())) {
                    r.similar.add(new Review(b.representativeSourceId(), b.name(), b.canonicalKey(), "SIMILAR_NAME",
                            "'" + a.name() + "'와 이름이 겹침. 상위/세부 음식일 수 있어 자동 통합하지 않음"));
                }
            }
        }
        return r;
    }

    private static void hold(Result r, Trace t, String reason, String detail) {
        t.fate = Fate.HELD;
        t.reason = reason;
        t.detail = detail;
        t.steps.add("보류(" + reason + "): " + detail);
        r.heldRows++;
        r.heldByReason.merge(reason, 1, Integer::sum);
        r.held.add(new Review(t.in.sourceId(), t.in.rawName(), t.key, reason, detail));
    }

    private static void hit(Result r, String id) {
        r.ruleHits.merge(id, 1, Integer::sum);
    }
}
