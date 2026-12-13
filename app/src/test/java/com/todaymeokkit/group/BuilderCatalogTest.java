package com.todaymeokkit.group;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Menu Data Builder가 넣은 확장 메뉴(source_ref 'mfds-nutri-std:*', default_position 없음)가
 * 기존 기능과 함께 동작하는지 (5-C 완료 조건): 대표 20개 시작 유지, 검색해서 목록에 추가, 방 후보 검색.
 * v1.1부터 검색은 카탈로그(CatalogQuery)만 본다 (CONTRACT §3.5): 카탈로그 밖 확장 메뉴(막창구이)는 검색되지 않고,
 * 카탈로그 메뉴(김치볶음밥)는 같은 canonical_key의 기존 menu 행에 연결된다.
 */
@RequiresMySql
class BuilderCatalogTest extends MySqlIntegrationTest {

    @BeforeEach
    void builderRows() {
        // Builder --apply와 같은 형태의 행 (테스트 데이터)
        jdbc.update("INSERT INTO menu (canonical_key, name, category, allergen_status, allergen_tags, source_ref) "
                + "VALUES ('막창구이', '막창구이', 'KOREAN', 'UNKNOWN', JSON_ARRAY(), 'mfds-nutri-std:D308-378120000-0001')");
        jdbc.update("INSERT INTO menu (canonical_key, name, category, allergen_status, allergen_tags, source_ref) "
                + "VALUES ('김치볶음밥', '김치 볶음밥', 'KOREAN', 'UNKNOWN', JSON_ARRAY(), 'mfds-nutri-std:D1')");
        jdbc.update("INSERT INTO menu_alias (alias_key, menu_id) SELECT '김치 볶음밥', id FROM menu WHERE canonical_key = '김치볶음밥'");
    }

    @Test
    void newListsStillStartWithDefaultTwentyAndCanAddExtensionMenus() throws Exception {
        Browser owner = new Browser();
        signupAndLogin(owner, "owner1", "민지");
        JsonNode g = json(post(owner, "/api/groups", "{\"name\":\"동아리용\"}"));
        JsonNode detail = json(getAs(owner, "/api/groups/" + g.get("id").asText()));
        List<String> names = new ArrayList<>();
        detail.get("menus").forEach(m -> names.add(m.get("name").asText()));
        assertThat(names).hasSize(20).doesNotContain("막창구이").startsWith("떡볶이");

        // 카탈로그 밖 확장 메뉴는 검색되지 않는다 (v1.1: 반영 후 비활성 대상, CONTRACT §2 반영 규칙 2)
        assertThat(json(getAs(owner, "/api/menus?q=막창")).size()).isZero();
        // 카탈로그 메뉴는 같은 canonical_key의 Builder 행 id로 찾는다
        JsonNode found = json(getAs(owner, "/api/menus?q=김치볶음"));
        String rowId = jdbc.queryForObject("SELECT id FROM menu WHERE canonical_key = '김치볶음밥'", String.class);
        assertThat(found.get(0).get("name").asText()).isEqualTo("김치볶음밥");
        assertThat(found.get(0).get("id").asText()).isEqualTo(rowId);
        List<String> ids = new ArrayList<>();
        detail.get("menus").forEach(m -> ids.add(m.get("menuId").asText()));
        ids.set(19, found.get(0).get("id").asText());
        mvc.perform(MockMvcRequestBuilders.put("/api/groups/" + g.get("id").asText() + "/menus").with(csrf())
                        .session(owner.session).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"menuIds\":[" + String.join(",", ids.stream().map(i -> "\"" + i + "\"").toList()) + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.menus[19].menuId").value(rowId));
    }

    @Test
    void roomsStartWithDefaultsAndFindExtensionMenusBySearch() throws Exception {
        Browser host = new Browser(), friend = new Browser();
        String code = createRoom(host, "민지");
        JsonNode room = json(getAs(host, "/api/rooms/" + code));
        // v1.1: 방은 카탈로그 기본 그리드로 시작한다(대표 20개가 아님, 명세 §6.4). 김치볶음밥 계열은 랜덤 칸이라 있을 수도 있다.
        boolean onGrid = false;
        for (JsonNode m : room.get("menus")) {
            assertThat(m.get("origin").asText()).isEqualTo("DEFAULT");
            onGrid |= m.get("name").asText().equals("김치볶음밥");
        }
        join(friend, code, "준호");
        post(host, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());

        JsonNode search = json(getAs(host, "/api/rooms/" + code + "/catalog?q=김치 볶음"));
        assertThat(search.get("items").get(0).get("name").asText()).isEqualTo("김치볶음밥"); // 카탈로그 이름
        assertThat(search.get("items").get(0).get("inRoom").asBoolean()).isEqualTo(onGrid);
        assertThat(json(getAs(host, "/api/rooms/" + code + "/catalog?q=김치 볶음밥")).get("exactMatch").asBoolean()).isTrue();
        // 카탈로그 밖 확장 메뉴는 방 검색에도 나오지 않고, 직접 추가 대상이다
        JsonNode outside = json(getAs(host, "/api/rooms/" + code + "/catalog?q=막창"));
        assertThat(outside.get("items").size()).isZero();
        assertThat(outside.get("exactMatch").asBoolean()).isFalse();

        // 띄어 쓰든 붙여 쓰든 같은 카탈로그 메뉴로 연결된다 (공백 무시)
        String phase = json(getAs(host, "/api/rooms/" + code)).get("phaseId").asText();
        post(host, "/api/rooms/" + code + "/phases/" + phase + "/ballots", "{\"menus\":[{\"customName\":\"김치볶음밥\"}]}")
                .andExpect(status().isCreated());
        post(friend, "/api/rooms/" + code + "/phases/" + phase + "/ballots", "{\"menus\":[{\"customName\":\"김치 볶음밥\"}]}")
                .andExpect(status().isCreated());
        // 두 표가 같은 방 후보 하나로 모인다: 그리드 카드가 있으면 그 행, 없으면 새 CATALOG 행 하나
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM room_menu WHERE origin = 'CATALOG'", Integer.class))
                .isEqualTo(onGrid ? 0 : 1);
        assertThat(jdbc.queryForObject("SELECT name FROM room_menu WHERE name_key = '김치볶음밥'", String.class)).isEqualTo("김치볶음밥");
        assertThat(jdbc.queryForObject("SELECT rm.catalog_menu_id = m.id FROM room_menu rm JOIN menu m "
                + "ON m.canonical_key = '김치볶음밥' WHERE rm.name_key = '김치볶음밥'", Boolean.class)).isTrue();
    }
}
