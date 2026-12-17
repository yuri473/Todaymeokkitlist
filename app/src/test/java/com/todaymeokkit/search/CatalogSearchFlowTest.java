package com.todaymeokkit.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.catalog.CatalogQuery;
import com.todaymeokkit.repository.MenuRepository;
import com.todaymeokkit.service.MenuCatalog;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * 메뉴 검색·이름 연결을 CatalogQuery로 바꾼 뒤의 경계 (docs/CONTRACT.md §3.5, 명세 §7).
 * - 검색·직접 입력 연결은 카탈로그(TSV)만 본다. menu 테이블에만 있는 메뉴는 나오지 않는다.
 * - 카탈로그 메뉴는 DB에 행이 있으면 그 id로, 없으면(반영 전) name_key = canonical_key로만 방 후보가 된다.
 * - 직접 추가·CSV는 room_menu에만 남고 공용 menu에 등록되지 않는다.
 * - menu 행이 비활성이 되어도 이미 만든 방의 후보 스냅샷은 그대로 보인다.
 */
@RequiresMySql
class CatalogSearchFlowTest extends MySqlIntegrationTest {

    @Autowired MenuRepository menuRepository;
    @Autowired CatalogQuery catalogQuery;

    @AfterEach
    void restoreDefaultMenus() {
        jdbc.update("UPDATE menu SET active = TRUE, search_eligible = TRUE WHERE default_position IS NOT NULL");
    }

    private record Room(String code, Browser host, Browser friend, String phaseId) {}

    private Room started() throws Exception {
        Browser host = new Browser(), friend = new Browser();
        String code = createRoom(host, "민지");
        join(friend, code, "준호");
        post(host, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());
        return new Room(code, host, friend, json(getAs(host, "/api/rooms/" + code)).get("phaseId").asText());
    }

    private JsonNode search(Room r, String q) throws Exception {
        return json(getAs(r.host(), "/api/rooms/" + r.code() + "/catalog?q=" + q));
    }

    private ResultActions suggest(Room r, Browser b, String menusJson) throws Exception {
        return post(b, "/api/rooms/" + r.code() + "/phases/" + r.phaseId() + "/ballots", "{\"menus\":[" + menusJson + "]}");
    }

    private int menuRows() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM menu", Integer.class);
    }

    private Map<String, Object> roomMenu(String nameKey) {
        return jdbc.queryForMap("SELECT origin, name, catalog_menu_id FROM room_menu WHERE name_key = ?", nameKey);
    }

    private static List<String> names(JsonNode items) {
        List<String> out = new ArrayList<>();
        items.forEach(i -> out.add(i.get("name").asText()));
        return out;
    }

    /** Builder 확장 메뉴처럼 menu 테이블에만 있는 행 (카탈로그 밖). cleanDatabase가 지운다. */
    private void insertOutsideCatalogRow(String key) {
        jdbc.update("INSERT INTO menu (canonical_key, name, category, allergen_status, allergen_tags, source_ref) "
                + "VALUES (?, ?, 'KOREAN', 'UNKNOWN', JSON_ARRAY(), 'mfds-nutri-std:TEST')", key, key);
    }

    @Nested
    class RoomSearch {
        @Test
        void catalogMenuWithoutDbRowIsFoundAndBecomesCatalogCandidate() throws Exception {
            Room r = started();
            int before = menuRows();
            // 완탕: 검색 전용(그리드에 나오지 않는다)이고 카탈로그 신규 메뉴라 DB 행이 없다
            JsonNode found = search(r, "완");
            assertThat(names(found.get("items"))).contains("완탕");
            JsonNode exact = search(r, "완탕");
            assertThat(exact.get("items").get(0).get("name").asText()).isEqualTo("완탕");
            assertThat(exact.get("items").get(0).get("inRoom").asBoolean()).isFalse();
            assertThat(exact.get("items").get(0).get("category").asText()).isEqualTo("CHINESE");
            assertThat(exact.get("exactMatch").asBoolean()).isTrue();

            // 분류 없이 제안해도 카탈로그 분류로 들어간다
            suggest(r, r.host(), "{\"customName\":\"완탕\"}").andExpect(status().isCreated());
            Map<String, Object> row = roomMenu("완탕");
            assertThat(row.get("origin")).isEqualTo("CATALOG");
            assertThat(row.get("catalog_menu_id")).isNull(); // 카탈로그 반영 전: canonical_key로만 연결
            assertThat(menuRows()).isEqualTo(before);
        }

        @Test
        void aliasResolvesToCatalogNameAndSameCandidate() throws Exception {
            Room r = started();
            // 치즈돈까스는 치즈돈가스의 별칭 (menu_alias_suggestions.tsv)
            JsonNode found = search(r, "치즈돈까스");
            assertThat(found.get("items").get(0).get("name").asText()).isEqualTo("치즈돈가스");
            assertThat(found.get("exactMatch").asBoolean()).isTrue();
            suggest(r, r.host(), "{\"customName\":\"치즈돈까스\"}").andExpect(status().isCreated());
            suggest(r, r.friend(), "{\"customName\":\"치즈 돈가스\"}").andExpect(status().isCreated());
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM room_menu WHERE name_key = '치즈돈가스'", Integer.class))
                    .isEqualTo(1);
            assertThat(roomMenu("치즈돈가스").get("name")).isEqualTo("치즈돈가스");
        }

        @Test
        void menuRowsOutsideCatalogAreNotSearchedOrResolved() throws Exception {
            insertOutsideCatalogRow("막창구이");
            Room r = started();
            JsonNode found = search(r, "막창");
            assertThat(found.get("items").size()).isZero();
            assertThat(found.get("exactMatch").asBoolean()).isFalse();
            // 직접 입력하면 이 방만의 직접 추가 메뉴 (분류 필요), menu 행에 연결하지 않는다
            suggest(r, r.host(), "{\"customName\":\"막창구이\"}").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.fields.category").exists());
            suggest(r, r.host(), "{\"customName\":\"막창구이\",\"category\":\"KOREAN\"}").andExpect(status().isCreated());
            Map<String, Object> row = roomMenu("막창구이");
            assertThat(row.get("origin")).isEqualTo("CUSTOM");
            assertThat(row.get("catalog_menu_id")).isNull();
        }

        @Test
        void customMenuStaysInRoomAndIsNotRegisteredInMenu() throws Exception {
            Room r = started();
            int before = menuRows();
            suggest(r, r.host(), "{\"customName\":\"우리집특제비빔국수\",\"category\":\"KOREAN\"}").andExpect(status().isCreated());
            assertThat(roomMenu("우리집특제비빔국수").get("origin")).isEqualTo("CUSTOM");
            assertThat(menuRows()).isEqualTo(before);
            // 다른 방의 검색에는 나오지 않는다
            Room other = started();
            assertThat(search(other, "우리집특제").get("items").size()).isZero();
        }

        @Test
        void catalogMenuWithDbRowLinksByCanonicalKey() throws Exception {
            Room r = started();
            // 삼겹살은 DB 대표 메뉴이고 매 방 고정 계열 카드다: 검색 결과는 방 메뉴로
            JsonNode found = search(r, "삼겹");
            assertThat(found.get("items").get(0).get("name").asText()).isEqualTo("삼겹살");
            assertThat(found.get("items").get(0).get("inRoom").asBoolean()).isTrue();
            // 띄어 써서 제안해도 방의 삼겹살 하나 (공백 무시 연결)
            String pork = found.get("items").get(0).get("roomMenuId").asText();
            suggest(r, r.host(), "{\"customName\":\"삼 겹살\"}").andExpect(status().isCreated())
                    .andExpect(jsonPath("$.myBallot.menuIds[0]").value(pork));
        }
    }

    @Nested
    class CsvAndGroups {
        private ResultActions upload(Browser b, String code, String csv) throws Exception {
            MockMultipartHttpServletRequestBuilder req = MockMvcRequestBuilders.multipart("/api/rooms/" + code + "/menu-imports");
            req.file(new MockMultipartFile("file", "menus.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8))).with(csrf());
            if (b.guest != null) req.cookie(b.cookies());
            return mvc.perform(req);
        }

        @Test
        void csvRowsResolveThroughCatalogWithoutTouchingMenu() throws Exception {
            insertOutsideCatalogRow("막창구이");
            Browser host = new Browser();
            String code = createRoom(host, "민지");
            int before = menuRows();
            // 돌솥비빔밥은 검색 전용(그리드에 나오지 않는다)
            String csv = "name,category\n돌솥 비빔밥,KOREAN\n막창구이,KOREAN\n동네분식특선,OTHER\n";
            upload(host, code, csv).andExpect(status().isCreated());
            // 카탈로그 별칭: canonical_key로 묶고 이름은 CSV 원문, DB 행이 없으니 외래키 없음
            Map<String, Object> dolsot = roomMenu("돌솥비빔밥");
            assertThat(dolsot.get("origin")).isEqualTo("CSV");
            assertThat(dolsot.get("name")).isEqualTo("돌솥 비빔밥");
            assertThat(dolsot.get("catalog_menu_id")).isNull();
            // 카탈로그 밖 menu 행과 이름이 같아도 연결하지 않는다
            assertThat(roomMenu("막창구이").get("catalog_menu_id")).isNull();
            assertThat(roomMenu("동네분식특선").get("catalog_menu_id")).isNull();
            assertThat(menuRows()).isEqualTo(before);
            // 별칭으로 이미 있는 그리드 카드와 같으면 중복 오류 (써브웨이 → 서브웨이, 매 방 고정 계열)
            upload(host, code, "name,category\n써브웨이,OTHER\n").andExpect(status().isBadRequest());
        }

        @Test
        void groupSearchListsOnlyCatalogMenusWithDbRows() throws Exception {
            insertOutsideCatalogRow("막창구이");
            Browser owner = new Browser();
            signupAndLogin(owner, "owner1", "민지");
            assertThat(json(getAs(owner, "/api/menus?q=막창")).size()).isZero();
            // 마라샹궈는 카탈로그 메뉴지만 아직 menu 행이 없어서 모임 목록에 넣을 수 없다
            assertThat(json(getAs(owner, "/api/menus?q=마라샹궈")).size()).isZero();
            JsonNode found = json(getAs(owner, "/api/menus?q=돈까스"));
            assertThat(found.get(0).get("name").asText()).isEqualTo("돈가스");
            assertThat(found.get(0).get("id").asText())
                    .isEqualTo(jdbc.queryForObject("SELECT id FROM menu WHERE canonical_key = '돈가스'", String.class));
            assertThat(json(getAs(owner, "/api/menus")).size()).isEqualTo(20); // 검색어 없음: 대표 메뉴
        }
    }

    @Nested
    class Records {
        @Test
        void deactivatedMenuRowKeepsExistingRoomSnapshot() throws Exception {
            Room r = started(); // 삼겹살은 매 방 고정 계열 카드(명세 §6.4)
            jdbc.update("UPDATE menu SET active = FALSE WHERE canonical_key = '삼겹살'");
            JsonNode room = json(getAs(r.host(), "/api/rooms/" + r.code()));
            assertThat(names(room.get("menus"))).contains("삼겹살");
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM menu WHERE canonical_key = '삼겹살'", Integer.class))
                    .isEqualTo(1);
        }
    }

    /** app.catalog.source=none (CatalogQuery 빈 없음)일 때의 대체 경로: menu 테이블의 활성·검색 허용 메뉴만. */
    @Nested
    class WithoutCatalogQuery {
        private MenuCatalog legacy() {
            return new MenuCatalog(new DefaultListableBeanFactory().getBeanProvider(CatalogQuery.class), menuRepository);
        }

        @Test
        void searchesActiveSearchableRowsOnly() {
            insertOutsideCatalogRow("막창구이");
            MenuCatalog finder = legacy();
            assertThat(finder.search("막창", 10)).extracting(MenuCatalog.Found::canonicalKey).containsExactly("막창구이");
            jdbc.update("UPDATE menu SET active = FALSE WHERE canonical_key = '막창구이'");
            assertThat(finder.search("막창", 10)).isEmpty();
            jdbc.update("UPDATE menu SET search_eligible = FALSE WHERE canonical_key = '떡볶이'");
            assertThat(finder.search("떡볶이", 10)).isEmpty();
            assertThat(finder.search("pizza", 10)).extracting(MenuCatalog.Found::name).containsExactly("피자");
            assertThat(finder.search("100%", 10)).isEmpty(); // LIKE 특수문자는 글자 그대로
        }

        @Test
        void resolvesAliasThenKeyAndSkipsInactive() {
            MenuCatalog finder = legacy();
            assertThat(finder.resolve("돈까스")).get().extracting(MenuCatalog.Found::canonicalKey).isEqualTo("돈가스");
            assertThat(finder.resolve(" 피자 ")).get().extracting(MenuCatalog.Found::menuId).isNotNull();
            assertThat(finder.resolve("마라샹궈")).isEmpty(); // 카탈로그에만 있고 DB에 없는 메뉴
            jdbc.update("UPDATE menu SET active = FALSE WHERE canonical_key = '돈가스'");
            assertThat(finder.resolve("돈까스")).isEmpty();
            assertThat(finder.resolve("돈가스")).isEmpty();
        }
    }

    @Test
    void tsvCatalogIsTheSearchSource() {
        // 이 테스트 묶음은 app.catalog.source=tsv로 돈다 (MySqlIntegrationTest)
        assertThat(catalogQuery.resolve("마라샹궈")).isPresent();
        assertThat(menuRepository.findByCanonicalKey("마라샹궈")).isEmpty();
    }
}
