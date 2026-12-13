package com.todaymeokkit.builder;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.*;
import java.util.Map;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

/**
 * 실제 MySQL(앱 테스트와 같은 격리 테스트 DB, Flyway로 마이그레이션된 상태)에서 --apply 검증 (T16).
 * TEST_DB_URL 이 있을 때만 실행된다.
 */
@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class DbApplierTest {
    @TempDir Path tmp;
    Connection c;

    @BeforeEach
    void connect() throws Exception {
        c = DriverManager.getConnection(System.getenv("TEST_DB_URL"),
                System.getenv().getOrDefault("TEST_DB_USERNAME", "menu_app"), System.getenv().getOrDefault("TEST_DB_PASSWORD", ""));
        Assumptions.assumeTrue(count("SELECT COUNT(*) FROM menu WHERE default_position IS NOT NULL") == 20,
                "테스트 DB가 마이그레이션되지 않음 (앱 테스트를 먼저 한 번 실행)");
        cleanup();
    }

    @AfterEach
    void close() throws Exception {
        cleanup();
        c.close();
    }

    private void cleanup() throws SQLException {
        try (Statement s = c.createStatement()) {
            s.executeUpdate("DELETE a FROM menu_alias a JOIN menu m ON m.id = a.menu_id WHERE m.default_position IS NULL "
                    + "AND (m.source_ref LIKE 'mfds-nutri-std:%' OR m.source_ref LIKE 'manual-test:%')");
            s.executeUpdate("DELETE FROM menu_alias WHERE alias_key IN ('자장면', '닭튀김')");
            s.executeUpdate("DELETE FROM menu WHERE default_position IS NULL AND (source_ref LIKE 'mfds-nutri-std:%' OR source_ref LIKE 'manual-test:%')");
        }
    }

    private int count(String sql) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) { rs.next(); return rs.getInt(1); }
    }

    private Map<String, String> env() {
        return Map.of("DB_URL", System.getenv("TEST_DB_URL"),
                "DB_USERNAME", System.getenv().getOrDefault("TEST_DB_USERNAME", "menu_app"),
                "DB_PASSWORD", System.getenv().getOrDefault("TEST_DB_PASSWORD", ""));
    }

    private int build(Path rules, String rows) throws Exception {
        Path in = tmp.resolve("raw-" + System.nanoTime() + ".csv");
        Fixtures.write(in, "source_id,raw_name,category_hint\n" + rows);
        return MenuDataBuilder.build(new MenuDataBuilder.Options(in, rules, tmp.resolve("out-" + System.nanoTime()), true), env());
    }

    private String defaultsFingerprint() throws SQLException {
        StringBuilder sb = new StringBuilder();
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(
                "SELECT id, canonical_key, name, name_en, category, source_ref FROM menu WHERE default_position IS NOT NULL ORDER BY id")) {
            while (rs.next()) for (int i = 1; i <= 6; i++) sb.append(rs.getString(i)).append('|');
        }
        return sb.toString();
    }

    @Test
    void upsertIsIdempotentAndKeepsDefaults() throws Exception {
        Path rules = Fixtures.rules(tmp.resolve("rules"));
        Fixtures.write(rules.resolve("aliases.csv"), "alias,canonical\n돈까스,돈가스\n닭튀김,치킨\n");
        String before = defaultsFingerprint();
        String rows = "D1,김치찌개_참치,음식\nD2,돈까스_등심,음식\nD3,김치 볶음밥,음식\nD4,닭튀김_후라이드,음식\nD5,짜장밥,음식\n";
        assertEquals(0, build(rules, rows));
        int builder = count("SELECT COUNT(*) FROM menu WHERE source_ref LIKE 'mfds-nutri-std:%'");
        assertEquals(2, builder); // 김치볶음밥, 짜장밥 (김치찌개·돈가스·치킨은 대표 메뉴와 일치 → 유지)
        assertEquals(before, defaultsFingerprint());
        assertEquals(1, count("SELECT COUNT(*) FROM menu_alias WHERE alias_key = '김치 볶음밥'"));
        assertEquals(1, count("SELECT COUNT(*) FROM menu_alias a JOIN menu m ON m.id = a.menu_id WHERE a.alias_key = '닭튀김' AND m.canonical_key = '치킨'"));
        // 같은 입력으로 다시 실행 → 추가·수정 0
        assertEquals(0, build(rules, rows));
        assertEquals(builder, count("SELECT COUNT(*) FROM menu WHERE source_ref LIKE 'mfds-nutri-std:%'"));
        assertEquals(before, defaultsFingerprint());
    }

    @Test
    void updatesBuilderRowsButKeepsManualAllergenAndNeverDeletes() throws Exception {
        Path rules = Fixtures.rules(tmp.resolve("rules"));
        assertEquals(0, build(rules, "D5,짜장밥,음식\nD6,부대찌개,음식\n"));
        try (Statement s = c.createStatement()) {
            s.executeUpdate("UPDATE menu SET allergen_status = 'REVIEWED', allergen_tags = JSON_ARRAY('wheat') WHERE canonical_key = '짜장밥'");
        }
        // 대표 행이 바뀌고(D0) 부대찌개는 이번 입력에 없음
        assertEquals(0, build(rules, "D0,짜장밥_간짜장,음식\nD5,짜장밥,음식\n"));
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(
                "SELECT source_ref, allergen_status, JSON_CONTAINS(allergen_tags, '\"wheat\"') FROM menu WHERE canonical_key = '짜장밥'")) {
            rs.next();
            assertEquals("mfds-nutri-std:D0", rs.getString(1));
            assertEquals("REVIEWED", rs.getString(2));
            assertEquals(1, rs.getInt(3));
        }
        assertEquals(1, count("SELECT COUNT(*) FROM menu WHERE canonical_key = '부대찌개'")); // 지우지 않음
    }

    @Test
    void conflictWithManualRowAbortsAndRollsBack() throws Exception {
        try (Statement s = c.createStatement()) {
            s.executeUpdate("INSERT INTO menu (canonical_key, name, category, allergen_tags, source_ref) VALUES ('부대찌개', '부대찌개', 'KOREAN', JSON_ARRAY(), 'manual-test:1')");
        }
        Path rules = Fixtures.rules(tmp.resolve("rules"));
        assertEquals(3, build(rules, "D5,짜장밥,음식\nD6,부대찌개,음식\n"));
        assertEquals(0, count("SELECT COUNT(*) FROM menu WHERE canonical_key = '짜장밥'")); // 앞서 넣은 행도 롤백
        assertEquals(0, count("SELECT COUNT(*) FROM menu WHERE source_ref LIKE 'mfds-nutri-std:%'"));
    }

    @Test
    void afterCatalogIsAppliedNewRowsStayInactive() throws Exception {
        Path rules = Fixtures.rules(tmp.resolve("rules"));
        // 카탈로그가 반영된 DB 흉내: 카탈로그 순서가 있는 행이 하나라도 있으면 반영된 것으로 본다
        try (Statement s = c.createStatement()) {
            s.executeUpdate("UPDATE menu SET catalog_order = 1 WHERE canonical_key = '떡볶이'");
        }
        try {
            assertEquals(0, build(rules, "D5,짜장밥,음식\n"));
            assertEquals(1, count("SELECT COUNT(*) FROM menu WHERE canonical_key = '짜장밥' AND NOT active"));
        } finally {
            try (Statement s = c.createStatement()) {
                s.executeUpdate("UPDATE menu SET catalog_order = NULL WHERE canonical_key = '떡볶이'");
            }
        }
        assertEquals(0, build(rules, "D7,부대찌개,음식\n")); // 반영 전 DB에서는 기존처럼 활성
        assertEquals(1, count("SELECT COUNT(*) FROM menu WHERE canonical_key = '부대찌개' AND active"));
    }
}
