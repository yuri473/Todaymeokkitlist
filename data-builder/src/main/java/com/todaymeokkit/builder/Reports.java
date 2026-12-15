package com.todaymeokkit.builder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

/** 정제 결과 파일과 리포트. 모두 임시 파일에 쓴 뒤 이동한다(명세 §10-6). */
final class Reports {
    private Reports() {}

    static void writeAll(Path dir, Pipeline.Result r, Rules rules, String inputSha, Map<String, String> upstream,
                         DbApplier.Summary db, String dbStatus) throws IOException {
        Files.createDirectories(dir);
        // normalized.csv
        StringBuilder n = new StringBuilder("canonical_key,name,category,allergen_status,allergen_tags,source_ref\n");
        for (Pipeline.Menu m : r.menus) {
            n.append(Csv.line(m.canonicalKey(), m.name(), m.category(), "UNKNOWN", "[]",
                    DbApplier.PREFIX + m.representativeSourceId())).append('\n');
        }
        atomic(dir.resolve("normalized.csv"), n.toString());
        // review.csv: 보류(저장 안 함) + 비슷한 이름(저장됨, 참고)
        StringBuilder rv = new StringBuilder("source_id,raw_name,canonical_key,reason\n");
        for (Pipeline.Review x : r.held) rv.append(Csv.line(x.sourceId(), x.rawName(), x.canonicalKey(), x.reason() + ": " + x.detail())).append('\n');
        for (Pipeline.Review x : r.similar) rv.append(Csv.line(x.sourceId(), x.rawName(), x.canonicalKey(), x.reason() + ": " + x.detail())).append('\n');
        atomic(dir.resolve("review.csv"), rv.toString());
        // excluded.csv: 제외 근거
        StringBuilder ex = new StringBuilder("source_id,raw_name,canonical_key,reason,rule\n");
        for (Pipeline.Trace t : r.traces) {
            if (t.fate == Pipeline.Fate.EXCLUDED) ex.append(Csv.line(t.in.sourceId(), t.in.rawName(), t.key, t.reason, t.detail)).append('\n');
        }
        atomic(dir.resolve("excluded.csv"), ex.toString());

        Map<String, Object> rep = new LinkedHashMap<>();
        rep.put("generatedAt", Instant.now().toString());
        rep.put("inputSha256", inputSha);
        rep.put("rulesVersion", rules.version);
        rep.put("upstream", upstream);
        Map<String, Object> counts = new LinkedHashMap<>();
        counts.put("inputRows", r.input);
        counts.put("excludedRows", r.excluded);
        counts.put("heldRows", r.heldRows);
        counts.put("outputMenus", r.menus.size());
        counts.put("mergedRows", r.merged);
        counts.put("similarNameNotes", r.similar.size());
        counts.put("invariant", "input = excluded + held + output + merged → " + r.input + " = " + r.excluded + " + "
                + r.heldRows + " + " + r.menus.size() + " + " + r.merged + " (" + (r.invariantHolds() ? "OK" : "FAIL") + ")");
        rep.put("counts", counts);
        rep.put("excludedByReason", r.excludedByReason);
        rep.put("heldByReason", r.heldByReason);
        rep.put("categoryCounts", r.categoryCounts);
        rep.put("ruleHits", r.ruleHits);
        Map<String, Object> keys = new LinkedHashMap<>();
        for (Pipeline.Menu m : r.menus) keys.put(m.canonicalKey(), m.sourceIds());
        rep.put("canonicalKeyToSourceIds", keys);
        if (db != null) {
            Map<String, Object> d = new LinkedHashMap<>();
            d.put("inserted", db.inserted());
            d.put("updated", db.updated());
            d.put("unchanged", db.unchanged());
            d.put("matchedDefault", db.matchedDefault());
            d.put("catalogManaged", db.catalogManaged());
            d.put("insertedInactive", db.insertedInactive());
            d.put("previousBuilderRowsNotInThisRun", db.previousNotInRun());
            d.put("aliasInserted", db.aliasInserted());
            d.put("aliasUnchanged", db.aliasUnchanged());
            d.put("aliasSkipped", db.aliasSkipped());
            rep.put("db", d);
        }
        rep.put("dbStatus", dbStatus);
        atomic(dir.resolve("report.json"), Json.write(rep));
        atomic(dir.resolve("report.md"), markdown(r, rules, inputSha, upstream, db, dbStatus));
    }

    private static String markdown(Pipeline.Result r, Rules rules, String sha, Map<String, String> up,
                                   DbApplier.Summary db, String dbStatus) {
        StringBuilder s = new StringBuilder("# Menu Data Builder 실행 리포트\n\n");
        s.append("- 입력 SHA-256: `").append(sha).append("`\n- 규칙 버전: `").append(rules.version).append("`\n");
        if (!up.isEmpty()) {
            s.append("\n## 원천 → 중간 CSV (adapt)\n\n| 항목 | 값 |\n|---|---|\n");
            up.forEach((k, v) -> s.append("| ").append(k).append(" | ").append(v).append(" |\n"));
        }
        s.append("\n## 정제 결과\n\n| 항목 | 건수 |\n|---|---:|\n")
                .append("| 입력 행(음식) | ").append(r.input).append(" |\n")
                .append("| 제외(식사 메뉴 아님) | ").append(r.excluded).append(" |\n")
                .append("| 보류(검수 필요, 저장 안 함) | ").append(r.heldRows).append(" |\n")
                .append("| **최종 메뉴** | **").append(r.menus.size()).append("** |\n")
                .append("| 병합된 추가 행 | ").append(r.merged).append(" |\n")
                .append("| 비슷한 이름 참고(통합 안 함) | ").append(r.similar.size()).append(" |\n\n")
                .append("검산: ").append(r.input).append(" = ").append(r.excluded).append(" + ").append(r.heldRows)
                .append(" + ").append(r.menus.size()).append(" + ").append(r.merged)
                .append(r.invariantHolds() ? " ✅\n" : " ❌\n");
        s.append("\n### 제외 사유\n\n| 사유 | 행 |\n|---|---:|\n");
        r.excludedByReason.forEach((k, v) -> s.append("| ").append(k).append(" | ").append(v).append(" |\n"));
        s.append("\n### 보류 사유\n\n| 사유 | 행 |\n|---|---:|\n");
        r.heldByReason.forEach((k, v) -> s.append("| ").append(k).append(" | ").append(v).append(" |\n"));
        s.append("\n### 분류별 메뉴 수\n\n| 분류 | 메뉴 |\n|---|---:|\n");
        r.categoryCounts.forEach((k, v) -> s.append("| ").append(k).append(" | ").append(v).append(" |\n"));
        if (db != null) {
            s.append("\n## DB 반영 (").append(dbStatus).append(")\n\n| 항목 | 건수 |\n|---|---:|\n")
                    .append("| 추가 | ").append(db.inserted()).append(" |\n| 수정 | ").append(db.updated())
                    .append(" |\n| 변경 없음 | ").append(db.unchanged()).append(" |\n| 대표 20개와 일치(유지) | ")
                    .append(db.matchedDefault()).append(" |\n| 음식 카탈로그 관리(유지) | ").append(db.catalogManaged())
                    .append(" |\n| 추가 중 비활성(카탈로그 반영 후) | ").append(db.insertedInactive())
                    .append(" |\n| 별칭 추가 | ").append(db.aliasInserted())
                    .append(" |\n| 별칭 변경 없음 | ").append(db.aliasUnchanged()).append(" |\n| 별칭 건너뜀 | ")
                    .append(db.aliasSkipped().size()).append(" |\n");
        } else {
            s.append("\n## DB 반영\n\n").append(dbStatus).append("\n");
        }
        s.append("\n## 변환 전후 예시\n\n| 원본 식품코드 | 원본 식품명 | 결과 | 처리 과정 |\n|---|---|---|---|\n");
        for (Pipeline.Trace t : examples(r)) {
            String result = switch (t.fate) {
                case OUTPUT, MERGED -> t.category + " · " + nameOf(r, t.key);
                case EXCLUDED -> "제외 " + t.reason;
                case HELD -> "보류 " + t.reason;
            };
            s.append("| ").append(t.in.sourceId()).append(" | ").append(md(t.in.rawName())).append(" | ").append(md(result))
                    .append(" | ").append(md(String.join(" → ", t.steps))).append(" |\n");
        }
        return s.toString();
    }

    /** 사례별로 하나씩: 대표명 추출·병합, 별칭, 공백 차이, 제외 각 사유, 보류 각 사유, 그대로 통과. */
    static List<Pipeline.Trace> examples(Pipeline.Result r) {
        List<Pipeline.Trace> out = new ArrayList<>();
        Set<String> kinds = new LinkedHashSet<>();
        for (Pipeline.Trace t : r.traces) {
            String kind;
            if (t.fate == Pipeline.Fate.MERGED && t.aliasTo != null) kind = "merged-alias";
            else if (t.fate == Pipeline.Fate.MERGED && t.in.rawName().contains("_")) kind = "merged-rep";
            else if (t.fate == Pipeline.Fate.MERGED && t.display.contains(" ")) kind = "merged-space";
            else if (t.fate == Pipeline.Fate.OUTPUT && !t.in.rawName().contains("_")) kind = "output-plain";
            else if (t.fate == Pipeline.Fate.OUTPUT) kind = "output-rep";
            else if (t.fate == Pipeline.Fate.EXCLUDED) kind = "excluded-" + t.reason;
            else if (t.fate == Pipeline.Fate.HELD) kind = "held-" + t.reason;
            else continue;
            if (kinds.add(kind)) out.add(t);
        }
        return out;
    }

    private static String nameOf(Pipeline.Result r, String key) {
        return r.menus.stream().filter(m -> m.canonicalKey().equals(key)).map(Pipeline.Menu::name).findFirst().orElse(key);
    }

    private static String md(String s) {
        return s == null ? "" : s.replace("|", "\\|").replace("\n", " ");
    }

    static void atomic(Path target, String content) throws IOException {
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.writeString(tmp, content, StandardCharsets.UTF_8);
        Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
