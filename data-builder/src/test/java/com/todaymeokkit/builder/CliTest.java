package com.todaymeokkit.builder;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.*;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CliTest {
    @TempDir Path tmp;

    private Path input(String body) throws Exception {
        Path p = tmp.resolve("raw-" + System.nanoTime() + ".csv");
        Fixtures.write(p, "source_id,raw_name,category_hint\n" + body);
        return p;
    }

    @Test
    void writesOutputsAndReportWithInvariant() throws Exception {
        Path rules = Fixtures.rules(tmp.resolve("rules"));
        Path in = input("D1,김치찌개_참치,음식\nD2,김치찌개,음식\nD3,커피_라떼,음식\nD4,정체불명,음식\n");
        Path out = tmp.resolve("out");
        int code = MenuDataBuilder.build(new MenuDataBuilder.Options(in, rules, out, false), Map.of());
        assertEquals(MenuDataBuilder.EXIT_OK, code); // 보류 행이 있어도 정상 종료
        assertEquals("canonical_key,name,category,allergen_status,allergen_tags,source_ref\n"
                + "김치찌개,김치찌개,KOREAN,UNKNOWN,[],mfds-nutri-std:D1\n", Files.readString(out.resolve("normalized.csv")));
        assertTrue(Files.readString(out.resolve("review.csv")).startsWith("source_id,raw_name,canonical_key,reason\nD4,"));
        String report = Files.readString(out.resolve("report.json"));
        assertTrue(report.contains("\"inputRows\": 4"));
        assertTrue(report.contains("(OK)"));
        assertTrue(Files.readString(out.resolve("report.md")).contains("변환 전후 예시"));
        assertFalse(Files.exists(out.resolve("report.json.tmp")));
    }

    @Test
    void exitCodes() throws Exception {
        Path rules = Fixtures.rules(tmp.resolve("rules"));
        assertEquals(2, MenuDataBuilder.run(new String[]{"--input", "a.csv"}));
        Path badHeader = tmp.resolve("bad.csv");
        Fixtures.write(badHeader, "id,name\n1,김밥\n");
        assertEquals(2, MenuDataBuilder.build(new MenuDataBuilder.Options(badHeader, rules, tmp.resolve("o1"), false), Map.of()));
        Path dup = input("D1,김밥,음식\nD1,라면,음식\n");
        assertEquals(2, MenuDataBuilder.build(new MenuDataBuilder.Options(dup, rules, tmp.resolve("o2"), false), Map.of()));
        Fixtures.write(rules.resolve("aliases.csv"), "alias,canonical\n가,나\n나,다\n");
        assertEquals(2, MenuDataBuilder.build(new MenuDataBuilder.Options(input("D1,김밥,음식\n"), rules, tmp.resolve("o3"), false), Map.of()));
        // --apply인데 DB 환경변수 없음 → 3, 정제 파일은 남는다
        Path rules2 = Fixtures.rules(tmp.resolve("rules2"));
        Path out4 = tmp.resolve("o4");
        assertEquals(3, MenuDataBuilder.build(new MenuDataBuilder.Options(input("D1,김치찌개,음식\n"), rules2, out4, true), Map.of()));
        assertTrue(Files.exists(out4.resolve("normalized.csv")));
        assertTrue(Files.readString(out4.resolve("report.json")).contains("실패"));
    }
}
