package com.todaymeokkit.builder;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** catalog 명령의 입력 검사 (DB 없이). 저장소의 data/catalog를 복사해 한 곳씩 망가뜨린다. */
class CatalogSourceTest {
    static final Path CATALOG = Path.of(System.getProperty("catalog.dir"));
    @TempDir Path tmp;

    @Test
    void repositoryCatalogPasses() throws Exception {
        CatalogSource s = CatalogSource.read(CATALOG);
        assertEquals(223, s.rows("menu_catalog.tsv").size());
        assertEquals(223, s.canonicalOf.size());
        assertEquals("삼겹살", s.canonicalOf.get("pork-belly-01"));
        assertEquals(11, s.sha256.size());
    }

    @Test
    void reportsBrokenReferencesTogether() throws Exception {
        Path dir = copy();
        replace(dir, "menu_features.tsv", "\tspicy\t", "\tno_such_tag\t");
        replace(dir, "menu_catalog.tsv", "\tpork-belly\t", "\tno-such-family\t");
        var e = assertThrows(CatalogSource.InvalidCatalogException.class, () -> CatalogSource.read(dir));
        assertTrue(e.problems.stream().anyMatch(p -> p.contains("없는 특징 no_such_tag")), e.problems.toString());
        assertTrue(e.problems.stream().anyMatch(p -> p.contains("없는 계열 no-such-family")), e.problems.toString());
    }

    @Test
    void rejectsAliasThatIsAnotherMenusKey() throws Exception {
        Path dir = copy();
        replace(dir, "menu_alias_suggestions.tsv", "자장면\t", "짬뽕\t");
        var e = assertThrows(CatalogSource.InvalidCatalogException.class, () -> CatalogSource.read(dir));
        assertTrue(e.problems.stream().anyMatch(p -> p.contains("다른 메뉴의 정식 키와 같은 별칭 짬뽕")), e.problems.toString());
    }

    @Test
    void missingFileAndCliExitCodes() throws Exception {
        Path dir = copy();
        Files.delete(dir.resolve("reason_dictionary.tsv"));
        var e = assertThrows(CatalogSource.InvalidCatalogException.class, () -> CatalogSource.read(dir));
        assertTrue(e.problems.contains("reason_dictionary.tsv: 파일이 없습니다"));

        Path out = tmp.resolve("out");
        assertEquals(MenuDataBuilder.EXIT_INPUT, CatalogCommand.run(new String[]{"--catalog", dir.toString(), "--output-dir", out.toString()}, Map.of()));
        assertTrue(Files.readString(out.resolve("catalog-report.md")).contains("파일이 없습니다"));
        assertEquals(MenuDataBuilder.EXIT_OK, CatalogCommand.run(new String[]{"--catalog", CATALOG.toString(), "--output-dir", out.toString()}, Map.of()));
        assertTrue(Files.readString(out.resolve("catalog-report.json")).contains("\"status\": \"검사만 (--apply 없음)\""));
        assertEquals(MenuDataBuilder.EXIT_DB, CatalogCommand.run(new String[]{"--catalog", CATALOG.toString(), "--output-dir", out.toString(), "--apply"}, Map.of()));
        assertEquals(MenuDataBuilder.EXIT_INPUT, CatalogCommand.run(new String[]{"--catalog", CATALOG.toString()}, Map.of()));
    }

    private Path copy() throws IOException {
        Path dir = Files.createDirectories(tmp.resolve("catalog"));
        try (var files = Files.list(CATALOG)) {
            for (Path f : files.filter(f -> f.toString().endsWith(".tsv")).toList()) Files.copy(f, dir.resolve(f.getFileName()));
        }
        return dir;
    }

    private static void replace(Path dir, String file, String from, String to) throws IOException {
        Path f = dir.resolve(file);
        String text = Files.readString(f, StandardCharsets.UTF_8);
        assertTrue(text.contains(from), file + " 에 " + from + " 없음");
        Files.writeString(f, text.replaceFirst(java.util.regex.Pattern.quote(from), to), StandardCharsets.UTF_8);
    }
}
