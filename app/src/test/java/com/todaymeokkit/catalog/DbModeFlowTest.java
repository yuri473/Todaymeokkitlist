package com.todaymeokkit.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.builder.CatalogApplier;
import com.todaymeokkit.builder.CatalogSource;
import com.todaymeokkit.support.MySqlIntegrationTest;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.util.Map;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * 최종 제출·시연 설정(app.catalog.source=db)으로 앱 전체를 띄운다 (docs/CONTRACT.md §3.4).
 * 운영 절차와 같은 순서: Flyway 마이그레이션 → Menu Data Builder catalog --apply → 앱 기동(DB에서 카탈로그를 읽음).
 * TSV 모드 테스트(CatalogSearchFlowTest)와 같은 흐름을 돌리되, 카탈로그 메뉴가 menu 행과 연결되는 점이 다르다.
 */
class DbModeFlowTest extends MySqlIntegrationTest {

    @Autowired CatalogQuery catalogQuery;

    /** 컨텍스트를 만들기 직전에 호출된다: 테스트 DB를 마이그레이션하고 카탈로그를 반영해 둔다. */
    @DynamicPropertySource
    static void dbMode(DynamicPropertyRegistry registry) throws Exception {
        String url = System.getenv("TEST_DB_URL");
        String user = System.getenv().getOrDefault("TEST_DB_USERNAME", "menu_app");
        String password = System.getenv().getOrDefault("TEST_DB_PASSWORD", "");
        Flyway.configure().dataSource(url, user, password).locations("classpath:db/migration").load().migrate();
        try (Connection c = DriverManager.getConnection(url, user, password)) {
            CatalogApplier.apply(c, CatalogSource.read(Path.of(System.getProperty("catalog.dir"))));
        }
        registry.add("app.catalog.source", () -> "db");
    }

    /** 이 묶음은 반영된 카탈로그를 그대로 쓴다(다른 테스트 묶음은 시작할 때 다시 비운다). */
    @Override
    protected void cleanCatalogTables() {}

    private int menuRows() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM menu", Integer.class);
    }

    private Long menuId(String key) {
        return jdbc.queryForObject("SELECT id FROM menu WHERE canonical_key = ?", Long.class, key);
    }

    private Map<String, Object> roomMenu(String code, String nameKey) {
        return jdbc.queryForMap("SELECT rm.origin, rm.name, rm.catalog_menu_id FROM room_menu rm"
                + " JOIN battle_room b ON b.id = rm.room_id WHERE b.code = ? AND rm.name_key = ?", code, nameKey);
    }

    private boolean inRoom(String code, String nameKey) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM room_menu rm JOIN battle_room b ON b.id = rm.room_id"
                + " WHERE b.code = ? AND rm.name_key = ?", Integer.class, code, nameKey) > 0;
    }

    /** 통합: 방 그리드(#12)가 카탈로그에서 기본 메뉴를 고르므로, 검사할 메뉴가 그리드에 없는 방을 쓴다. */
    private String roomWithout(Browser host, String... keys) throws Exception {
        for (int i = 0; i < 30; i++) {
            String code = createRoom(host, "민지");
            if (java.util.Arrays.stream(keys).noneMatch(k -> inRoom(code, k))) return code;
        }
        throw new AssertionError("그리드에 " + String.join(",", keys) + "이 없는 방을 만들지 못함");
    }

    private record Room(String code, Browser host, String phaseId) {}

    private Room started() throws Exception {
        Browser host = new Browser(), friend = new Browser();
        String code = roomWithout(host, "마라샹궈", "치즈돈가스");
        join(friend, code, "준호");
        post(host, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());
        return new Room(code, host, json(getAs(host, "/api/rooms/" + code)).get("phaseId").asText());
    }

    private ResultActions suggest(Room r, String menusJson) throws Exception {
        return post(r.host(), "/api/rooms/" + r.code() + "/phases/" + r.phaseId() + "/ballots", "{\"menus\":[" + menusJson + "]}");
    }

    @Test
    void catalogIsReadFromDatabaseWithMenuRows() {
        assertThat(catalogQuery).isInstanceOf(SnapshotCatalogQuery.class);
        assertThat(catalogQuery.activeMenus()).hasSize(223);
        assertThat(catalogQuery.menu("마라샹궈")).isPresent();
        assertThat(menuId("마라샹궈")).isNotNull(); // TSV 모드와 달리 DB 행이 있다
    }

    @Test
    void roomSearchSuggestAndDirectAddLinkCatalogRowsOnly() throws Exception {
        Room r = started();
        int before = menuRows();
        JsonNode found = json(getAs(r.host(), "/api/rooms/" + r.code() + "/catalog?q=마라샹궈"));
        assertThat(found.get("exactMatch").asBoolean()).isTrue();
        // 카탈로그 메뉴, 별칭, 카탈로그에 없는 직접 입력을 한 번에 제안
        suggest(r, "{\"customName\":\"마라샹궈\"},{\"customName\":\"치즈돈까스\"},"
                + "{\"customName\":\"동네분식특선\",\"category\":\"OTHER\"}").andExpect(status().isCreated());
        assertThat(roomMenu(r.code(), "마라샹궈")).containsEntry("origin", "CATALOG").containsEntry("catalog_menu_id", menuId("마라샹궈"));
        assertThat(roomMenu(r.code(), "치즈돈가스")).containsEntry("catalog_menu_id", menuId("치즈돈가스")); // 별칭은 대표 이름으로
        assertThat(roomMenu(r.code(), "동네분식특선").get("catalog_menu_id")).isNull(); // 방에만 남고 공용 menu에 등록 안 함
        assertThat(menuRows()).isEqualTo(before);
    }

    @Test
    void csvImportResolvesThroughDbCatalogAndRejectsAliasDuplicates() throws Exception {
        Browser host = new Browser();
        String code = roomWithout(host, "치즈돈가스");
        int before = menuRows();
        // 별칭 중복 검사의 대표 메뉴(짜장면)가 그리드에 없으면 같은 CSV로 먼저 넣는다
        String jjajang = inRoom(code, "짜장면") ? "" : "짜장면,CHINESE\n";
        MockMultipartHttpServletRequestBuilder req = MockMvcRequestBuilders.multipart("/api/rooms/" + code + "/menu-imports");
        req.file(new MockMultipartFile("file", "menus.csv", "text/csv",
                ("name,category\n치즈돈까스,JAPANESE\n동네분식특선,OTHER\n" + jjajang).getBytes(StandardCharsets.UTF_8))).with(csrf());
        req.cookie(host.cookies());
        mvc.perform(req).andExpect(status().isCreated());
        assertThat(roomMenu(code, "치즈돈가스")).containsEntry("origin", "CSV").containsEntry("catalog_menu_id", menuId("치즈돈가스"));
        assertThat(roomMenu(code, "동네분식특선").get("catalog_menu_id")).isNull();
        assertThat(menuRows()).isEqualTo(before);

        MockMultipartHttpServletRequestBuilder dup = MockMvcRequestBuilders.multipart("/api/rooms/" + code + "/menu-imports");
        dup.file(new MockMultipartFile("file", "menus.csv", "text/csv",
                "name,category\n자장면,CHINESE\n".getBytes(StandardCharsets.UTF_8))).with(csrf());
        dup.cookie(host.cookies());
        mvc.perform(dup).andExpect(status().isBadRequest()); // 자장면 → 짜장면(대표 메뉴)과 중복
    }

    @Test
    void groupSearchFindsAppliedCatalogMenus() throws Exception {
        Browser owner = new Browser();
        signupAndLogin(owner, "owner1", "민지");
        JsonNode found = json(getAs(owner, "/api/menus?q=마라샹궈"));
        assertThat(found.get(0).get("id").asText()).isEqualTo(String.valueOf(menuId("마라샹궈")));
        assertThat(json(getAs(owner, "/api/menus")).size()).isEqualTo(20);
    }

    @Test
    void reapplyKeepsExistingRoomRecords() throws Exception {
        Room r = started();
        suggest(r, "{\"customName\":\"마라샹궈\"}").andExpect(status().isCreated());
        JsonNode before = json(getAs(r.host(), "/api/rooms/" + r.code())).get("menus");
        int rows = menuRows();
        assertThat(applyCatalog().nothingChanged()).isTrue();
        assertThat(json(getAs(r.host(), "/api/rooms/" + r.code())).get("menus")).isEqualTo(before);
        assertThat(menuRows()).isEqualTo(rows);
    }
}
