package com.todaymeokkit.builder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.*;

/**
 * <pre>data-builder catalog --catalog data/catalog --output-dir build/catalog [--apply]</pre>
 * --apply 없이: TSV 11개를 검사하고 리포트만 쓴다. --apply: 검사 통과 후 DB에 한 트랜잭션으로 반영한다.
 * DB 접속은 기존 명령과 같은 DB_URL, DB_USERNAME, DB_PASSWORD 환경변수. 종료 코드도 같다(0/2/3).
 */
final class CatalogCommand {
    static final String USAGE = "data-builder catalog --catalog <data/catalog> --output-dir <dir> [--apply]";

    private CatalogCommand() {}

    static int run(String[] args, Map<String, String> env) {
        Path dir = null, out = null;
        boolean apply = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--catalog" -> dir = i + 1 < args.length ? Path.of(args[++i]) : null;
                case "--output-dir" -> out = i + 1 < args.length ? Path.of(args[++i]) : null;
                case "--apply" -> apply = true;
                default -> { dir = null; i = args.length; }
            }
        }
        if (dir == null || out == null) {
            System.err.println("usage: " + USAGE);
            return MenuDataBuilder.EXIT_INPUT;
        }

        CatalogSource src;
        try {
            src = CatalogSource.read(dir);
        } catch (CatalogSource.InvalidCatalogException e) {
            System.err.println("error: " + e.getMessage());
            writeQuietly(out, null, null, "실패: 카탈로그 검사 " + e.problems.size() + "건", e.problems);
            return MenuDataBuilder.EXIT_INPUT;
        } catch (IOException e) {
            System.err.println("error: " + e.getMessage());
            return MenuDataBuilder.EXIT_INPUT;
        }
        System.out.printf("catalog %s: menus=%d families=%d aliases=%d tags=%d features=%d reasons=%d reasonOptions=%d%n",
                CatalogSource.VERSION, src.rows("menu_catalog.tsv").size(), src.rows("menu_families.tsv").size(),
                src.rows("menu_alias_suggestions.tsv").size(), src.rows("feature_dictionary.tsv").size(),
                src.rows("menu_features.tsv").size(), src.rows("reason_dictionary.tsv").size(),
                src.rows("menu_reason_options.tsv").size());
        if (!apply) {
            return writeQuietly(out, src, null, "검사만 (--apply 없음)", List.of()) ? MenuDataBuilder.EXIT_OK : MenuDataBuilder.EXIT_INPUT;
        }

        String url = env.get("DB_URL");
        if (url == null || url.isBlank()) {
            System.err.println("error: --apply에는 DB_URL, DB_USERNAME, DB_PASSWORD 환경변수가 필요합니다");
            writeQuietly(out, src, null, "실패: DB 환경변수 없음", List.of());
            return MenuDataBuilder.EXIT_DB;
        }
        try (Connection c = DriverManager.getConnection(url, env.getOrDefault("DB_USERNAME", ""), env.getOrDefault("DB_PASSWORD", ""))) {
            CatalogApplier.Summary s = CatalogApplier.apply(c, src);
            writeQuietly(out, src, s, s.nothingChanged() ? "성공 (변경 없음)" : "성공", List.of());
            System.out.printf("db: menus inserted=%d updated=%d unchanged=%d inactivated=%d otherUntouched=%d | "
                            + "families inserted=%d updated=%d | aliases inserted=%d updated=%d cleared=%d | derived %s%n",
                    s.menusInserted(), s.menusUpdated(), s.menusUnchanged(), s.menusInactivated(), s.otherMenusUntouched(),
                    s.familiesInserted(), s.familiesUpdated(), s.aliasesInserted(), s.aliasesUpdated(), s.aliasesCleared(),
                    s.derivedReplaced() ? "replaced" : "unchanged");
            return MenuDataBuilder.EXIT_OK;
        } catch (CatalogApplier.ConflictException e) {
            System.err.println("error: " + e.getMessage());
            writeQuietly(out, src, null, "실패(롤백): 기존 데이터와 충돌", e.conflicts);
            return MenuDataBuilder.EXIT_DB;
        } catch (Exception e) {
            System.err.println("error: DB 적용 실패, 롤백했습니다: " + e.getMessage());
            writeQuietly(out, src, null, "실패(롤백): " + e.getMessage(), List.of());
            return MenuDataBuilder.EXIT_DB;
        }
    }

    /** catalog-report.json / catalog-report.md. 실패해도 남긴다. */
    static boolean writeQuietly(Path out, CatalogSource src, CatalogApplier.Summary s, String status, List<String> problems) {
        try {
            Files.createDirectories(out);
            Map<String, Object> j = new LinkedHashMap<>();
            j.put("catalogVersion", CatalogSource.VERSION);
            j.put("status", status);
            Map<String, Object> files = new LinkedHashMap<>();
            if (src != null) {
                src.sha256.forEach((f, sha) -> files.put(f, Map.of("rows", src.rows(f).size(), "sha256", sha)));
            }
            j.put("files", files);
            j.put("problems", problems);
            Map<String, Object> db = null;
            if (s != null) {
                db = new LinkedHashMap<>();
                db.put("menusInserted", s.menusInserted());
                db.put("menusUpdated", s.menusUpdated());
                db.put("menusUnchanged", s.menusUnchanged());
                db.put("menusInactivated", s.menusInactivated());
                db.put("menusRemovedFromCatalog", s.menusRemovedFromCatalog());
                db.put("otherMenusUntouched", s.otherMenusUntouched());
                db.put("familiesInserted", s.familiesInserted());
                db.put("familiesUpdated", s.familiesUpdated());
                db.put("familiesUnchanged", s.familiesUnchanged());
                db.put("aliasesInserted", s.aliasesInserted());
                db.put("aliasesUpdated", s.aliasesUpdated());
                db.put("aliasesUnchanged", s.aliasesUnchanged());
                db.put("aliasesCleared", s.aliasesCleared());
                db.put("derivedReplaced", s.derivedReplaced());
                db.put("derivedRows", s.derivedRows());
            }
            j.put("db", db);
            Reports.atomic(out.resolve("catalog-report.json"), Json.write(j));

            StringBuilder md = new StringBuilder("# 음식 카탈로그 반영 리포트\n\n");
            md.append("- 카탈로그: ").append(CatalogSource.VERSION).append("\n- 상태: ").append(status).append("\n\n");
            if (!files.isEmpty()) {
                md.append("| 파일 | 행 | SHA-256 |\n|---|---:|---|\n");
                src.sha256.forEach((f, sha) -> md.append("| ").append(f).append(" | ").append(src.rows(f).size())
                        .append(" | `").append(sha).append("` |\n"));
                md.append('\n');
            }
            if (db != null) {
                md.append("| DB 반영 | 건수 |\n|---|---:|\n");
                db.forEach((k, v) -> { if (!(v instanceof Map)) md.append("| ").append(k).append(" | ").append(v).append(" |\n"); });
                md.append("\n비활성(active=FALSE)은 카탈로그 밖의 데이터 메뉴만 대상이며, 어떤 메뉴도 지우지 않았습니다.\n\n");
            }
            if (!problems.isEmpty()) {
                md.append("## 문제\n\n");
                problems.forEach(p -> md.append("- ").append(p.replace("\n", " ")).append('\n'));
            }
            Reports.atomic(out.resolve("catalog-report.md"), md.toString());
            return true;
        } catch (IOException e) {
            System.err.println("error: 리포트 출력 실패 " + e.getMessage());
            return false;
        }
    }
}
