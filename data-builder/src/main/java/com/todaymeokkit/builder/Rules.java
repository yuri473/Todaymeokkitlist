package com.todaymeokkit.builder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;

/**
 * 규칙 파일 (data/rules). 실행 전에 모두 검증하고, 잘못된 규칙이면 실행하지 않는다 (명세 §10-2).
 * <ul>
 *   <li>aliases.csv — alias,canonical : 명시한 표기만 합친다. 한 단계, 연쇄·순환·중복 금지</li>
 *   <li>exclude_rules.csv — match,pattern,reason : 일반 식사 메뉴가 아닌 항목 제외</li>
 *   <li>category_rules.csv — priority,match,pattern,category : 같은 priority에서 둘 이상 분류가 나오면 보류</li>
 *   <li>category_overrides.csv — canonical_key,category : 검토를 거친 분류 지정 (가장 우선)</li>
 * </ul>
 * match: exact | prefix | suffix | contains. 패턴과 이름은 모두 {@link Names#key} 형태(공백 제거)로 비교한다.
 */
public final class Rules {
    public static final Set<String> CATEGORIES = Set.of("KOREAN", "CHINESE", "JAPANESE", "WESTERN", "OTHER");
    public static final Set<String> EXCLUDE_REASONS = Set.of("BEVERAGE", "DESSERT_BAKERY", "SIDE_DISH", "CONDIMENT", "SINGLE_INGREDIENT");
    private static final Set<String> MATCHES = Set.of("exact", "prefix", "suffix", "contains");

    public record Alias(String aliasKey, String canonicalKey, String canonicalName) {}
    public record Pattern(String match, String pattern, String value, int priority, int line) {
        boolean test(String key) {
            return switch (match) {
                case "exact" -> key.equals(pattern);
                case "prefix" -> key.startsWith(pattern);
                case "suffix" -> key.endsWith(pattern);
                default -> key.contains(pattern);
            };
        }
        public String id() { return match + ":" + pattern; }
    }

    public final Map<String, Alias> aliases = new LinkedHashMap<>();
    public final List<Pattern> excludes = new ArrayList<>();
    public final List<Pattern> categoryRules = new ArrayList<>();
    public final Map<String, String> overrides = new LinkedHashMap<>();
    public String version = "";

    public static final class RuleException extends Exception {
        public RuleException(String message) { super(message); }
    }

    public static Rules load(Path dir) throws IOException, RuleException {
        Rules r = new Rules();
        MessageDigest sha = sha256();
        for (String name : List.of("aliases.csv", "exclude_rules.csv", "category_rules.csv", "category_overrides.csv")) {
            Path f = dir.resolve(name);
            if (!Files.isRegularFile(f)) throw new RuleException("규칙 파일이 없습니다: " + f);
            byte[] bytes = Files.readAllBytes(f);
            sha.update(name.getBytes(StandardCharsets.UTF_8));
            sha.update(bytes);
            List<Csv.Row> rows;
            try {
                rows = Csv.parse(Csv.readUtf8Strict(f));
            } catch (Csv.SyntaxException e) {
                throw new RuleException(name + " " + e.getMessage());
            }
            rows = rows.stream().filter(row -> !row.fields().get(0).startsWith("#")).toList();
            if (rows.isEmpty()) throw new RuleException(name + ": 헤더가 없습니다");
            List<Csv.Row> body = rows.subList(1, rows.size());
            switch (name) {
                case "aliases.csv" -> r.loadAliases(body);
                case "exclude_rules.csv" -> r.loadExcludes(body);
                case "category_rules.csv" -> r.loadCategoryRules(body);
                default -> r.loadOverrides(body);
            }
        }
        r.version = "sha256:" + HexFormat.of().formatHex(sha.digest()).substring(0, 16);
        return r;
    }

    private void loadAliases(List<Csv.Row> rows) throws RuleException {
        Map<String, String> canonicalNames = new HashMap<>();
        for (Csv.Row row : rows) {
            need(row, 2, "aliases.csv");
            String alias = Names.key(row.fields().get(0)), canonical = Names.key(row.fields().get(1));
            if (alias.isEmpty() || canonical.isEmpty()) throw new RuleException("aliases.csv " + row.line() + "행: 빈 값");
            if (alias.equals(canonical)) throw new RuleException("aliases.csv " + row.line() + "행: 자기 자신을 가리킴");
            if (aliases.containsKey(alias)) throw new RuleException("aliases.csv " + row.line() + "행: 중복 별칭 " + alias);
            aliases.put(alias, new Alias(alias, canonical, Names.display(row.fields().get(1))));
            canonicalNames.put(canonical, Names.display(row.fields().get(1)));
        }
        for (Alias a : aliases.values()) {
            if (aliases.containsKey(a.canonicalKey())) {
                throw new RuleException("aliases.csv: 연쇄/순환 별칭 " + a.aliasKey() + " → " + a.canonicalKey() + " → ...");
            }
        }
    }

    private void loadExcludes(List<Csv.Row> rows) throws RuleException {
        Set<String> seen = new HashSet<>();
        for (Csv.Row row : rows) {
            need(row, 3, "exclude_rules.csv");
            Pattern p = pattern(row, row.fields().get(0), row.fields().get(1), row.fields().get(2), 0, "exclude_rules.csv");
            if (!EXCLUDE_REASONS.contains(p.value())) throw new RuleException("exclude_rules.csv " + row.line() + "행: 알 수 없는 사유 " + p.value());
            if (!seen.add(p.id())) throw new RuleException("exclude_rules.csv " + row.line() + "행: 중복 규칙 " + p.id());
            excludes.add(p);
        }
    }

    private void loadCategoryRules(List<Csv.Row> rows) throws RuleException {
        Set<String> seen = new HashSet<>();
        for (Csv.Row row : rows) {
            need(row, 4, "category_rules.csv");
            int priority;
            try {
                priority = Integer.parseInt(row.fields().get(0).strip());
            } catch (NumberFormatException e) {
                throw new RuleException("category_rules.csv " + row.line() + "행: priority는 정수");
            }
            Pattern p = pattern(row, row.fields().get(1), row.fields().get(2), row.fields().get(3), priority, "category_rules.csv");
            if (!CATEGORIES.contains(p.value())) throw new RuleException("category_rules.csv " + row.line() + "행: 알 수 없는 분류 " + p.value());
            if (!seen.add(p.id())) throw new RuleException("category_rules.csv " + row.line() + "행: 중복 규칙 " + p.id());
            categoryRules.add(p);
        }
    }

    private void loadOverrides(List<Csv.Row> rows) throws RuleException {
        for (Csv.Row row : rows) {
            need(row, 2, "category_overrides.csv");
            String key = Names.key(row.fields().get(0)), cat = row.fields().get(1).strip();
            if (!CATEGORIES.contains(cat)) throw new RuleException("category_overrides.csv " + row.line() + "행: 알 수 없는 분류 " + cat);
            if (overrides.put(key, cat) != null) throw new RuleException("category_overrides.csv " + row.line() + "행: 중복 키 " + key);
        }
    }

    private static Pattern pattern(Csv.Row row, String match, String pattern, String value, int priority, String file)
            throws RuleException {
        String m = match.strip();
        if (!MATCHES.contains(m)) throw new RuleException(file + " " + row.line() + "행: match는 exact/prefix/suffix/contains");
        String k = Names.key(pattern);
        if (k.isEmpty()) throw new RuleException(file + " " + row.line() + "행: 빈 패턴");
        return new Pattern(m, k, value.strip(), priority, row.line());
    }

    private static void need(Csv.Row row, int n, String file) throws RuleException {
        if (row.fields().size() != n) throw new RuleException(file + " " + row.line() + "행: 열은 " + n + "개여야 합니다");
    }

    static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
