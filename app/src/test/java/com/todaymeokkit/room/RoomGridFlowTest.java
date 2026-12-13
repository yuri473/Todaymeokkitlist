package com.todaymeokkit.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.util.*;
import org.junit.jupiter.api.Test;

/**
 * 방별 기본 그리드와 계열 펼치기 (명세 §6.4, §6.5, UX U05). 카탈로그는 tsv 구현.
 * 랜덤 결과의 내용이 아니라, 방마다 한 번 정해지고 모두에게 같다는 것과 펼치기 규칙을 본다.
 */
@RequiresMySql
class RoomGridFlowTest extends MySqlIntegrationTest {

    private JsonNode view(Browser b, String code) throws Exception {
        return json(getAs(b, "/api/rooms/" + code));
    }

    /** 카드만: 대분류 → 칸 순서의 메뉴 이름. */
    private static Map<String, List<String>> cards(JsonNode room) {
        Map<String, TreeMap<Integer, String>> byCategory = new TreeMap<>();
        for (JsonNode m : room.get("menus")) {
            if (m.get("slot").isNull()) continue;
            byCategory.computeIfAbsent(m.get("displayCategory").asText(), k -> new TreeMap<>())
                    .put(m.get("slot").asInt(), m.get("name").asText());
        }
        Map<String, List<String>> out = new TreeMap<>();
        byCategory.forEach((k, v) -> out.put(k, List.copyOf(v.values())));
        return out;
    }

    private static List<JsonNode> family(JsonNode room, String familyKey) {
        List<JsonNode> out = new ArrayList<>();
        room.get("menus").forEach(m -> { if (familyKey.equals(m.get("family").asText(null))) out.add(m); });
        out.sort(Comparator.comparingInt(m -> m.get("expandOrder").asInt(0)));
        return out;
    }

    private String phaseId(Browser b, String code) throws Exception {
        return view(b, code).get("phaseId").asText();
    }

    private String ids(String... menuIds) {
        StringJoiner j = new StringJoiner(",", "{\"menus\":[", "]}");
        for (String id : menuIds) j.add("{\"menuId\":\"" + id + "\"}");
        return j.toString();
    }

    @Test
    void gridIsFixedAtCreationAndSameForEveryone() throws Exception {
        Browser host = new Browser(), friend = new Browser();
        String code = createRoom(host, "민지");
        join(friend, code, "준호");
        JsonNode first = view(host, code);
        Map<String, List<String>> grid = cards(first);

        assertThat(grid.keySet()).containsExactlyInAnyOrder("KOREAN", "CHINESE", "JAPANESE", "WESTERN", "BUNSIK",
                "CHICKEN_BURGER", "OTHER");
        assertThat(grid.get("KOREAN")).hasSize(12).startsWith("삼겹살");
        assertThat(grid.get("BUNSIK")).hasSize(7);
        assertThat(grid.get("CHICKEN_BURGER")).hasSize(6).element(2).isEqualTo("서브웨이"); // 고정 계열 3번째
        assertThat(cards(view(friend, code))).isEqualTo(grid);   // 게스트 참가자도 같은 목록·순서

        post(host, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());
        assertThat(cards(view(friend, code))).isEqualTo(grid);   // 시작·재조회에도 다시 뽑지 않는다
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM room_menu WHERE grid_slot IS NOT NULL", Integer.class))
                .isEqualTo(73);
        assertThat(jdbc.queryForObject("SELECT COUNT(DISTINCT family_key) FROM room_menu WHERE grid_slot IS NOT NULL",
                Integer.class)).isEqualTo(73); // 같은 방에 같은 계열 카드는 한 번
    }

    @Test
    void expandFamiliesBringAllTheirOptions() throws Exception {
        Browser host = new Browser();
        String code = createRoom(host, "민지");
        JsonNode room = view(host, code);

        List<JsonNode> pasta = family(room, "pasta");
        assertThat(pasta).extracting(m -> m.get("name").asText())
                .containsExactly("토마토파스타", "크림파스타", "로제파스타", "까르보나라");
        assertThat(pasta.stream().filter(m -> !m.get("slot").isNull()).count()).isEqualTo(1); // 카드는 하나
        // 펼치기 없는 계열은 펼치기 순서가 없다
        for (JsonNode m : family(room, "pork-belly")) assertThat(m.get("expandOrder").isNull()).isTrue();
        int options = 0;
        for (JsonNode m : room.get("menus")) if (!m.get("expandOrder").isNull()) options++;
        // 6계열 17개 (명세 §6.5). 찜닭만 랜덤 칸 계열이라 그리드에 없으면 그 2개가 빠진다
        boolean jjimdak = !family(room, "jjimdak").isEmpty();
        assertThat(options).isEqualTo(jjimdak ? 17 : 15);
    }

    @Test
    void onlyOneExpandOptionPerFamily() throws Exception {
        Browser host = new Browser(), friend = new Browser();
        String code = createRoom(host, "민지");
        join(friend, code, "준호");
        post(host, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());
        JsonNode room = view(host, code);
        List<JsonNode> chicken = family(room, "chicken");
        String fried = chicken.get(0).get("id").asText(), seasoned = chicken.get(1).get("id").asText();
        String url = "/api/rooms/" + code + "/phases/" + phaseId(host, code) + "/ballots";

        post(host, url, ids(fried, seasoned)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.fields.menus").exists());
        // 다른 계열 펼치기 후보와는 함께 고를 수 있다
        String burger = family(room, "burger").get(0).get("id").asText();
        post(host, url, ids(seasoned, burger)).andExpect(status().isCreated());
        // 검색 전용 같은 계열 메뉴(포괄명 '치킨')는 펼치기 후보가 아니라 제한 밖 (명세 §6.5 마지막 문단)
        post(friend, url, "{\"menus\":[{\"menuId\":\"" + fried + "\"},{\"customName\":\"치킨\"}]}")
                .andExpect(status().isCreated());
    }

    @Test
    void groupListDoesNotReplaceGrid() throws Exception {
        Browser owner = new Browser();
        signupAndLogin(owner, "owner1", "민지");
        String g = json(post(owner, "/api/groups", "{\"name\":\"점심팟\"}").andExpect(status().isCreated()))
                .get("id").asText();
        String code = json(post(owner, "/api/rooms", "{}")).get("code").asText();
        Map<String, List<String>> grid = cards(view(owner, code));

        JsonNode withGroup = json(putAs(owner, "/api/rooms/" + code + "/settings",
                "{\"title\":\"점심\",\"groupId\":\"" + g + "\"}"));
        assertThat(cards(withGroup)).isEqualTo(grid);
        JsonNode back = json(putAs(owner, "/api/rooms/" + code + "/settings", "{\"title\":\"점심\",\"groupId\":null}"));
        assertThat(cards(back)).isEqualTo(grid);
        for (JsonNode m : back.get("menus")) assertThat(m.get("origin").asText()).isNotEqualTo("GROUP");

        // 모임 방으로 바로 만들어도 그리드가 있다
        JsonNode groupRoom = json(post(owner, "/api/rooms", "{\"groupId\":\"" + g + "\"}"));
        assertThat(cards(groupRoom).get("KOREAN")).hasSize(12);
    }

    /**
     * 모임 방 (명세 §8): 직전 완료 방 하나의 최초 순점수 상위 최대 3개를 '지난번 선택했던 메뉴'로 그대로 보여 주고,
     * 절대 제외된 메뉴는 빼며, 하단 기본 그리드에서는 그 계열 전체를 뺀다. 첫 이용이면 없다.
     */
    @Test
    void groupRoomShowsPreviousTopAndHidesTheirFamiliesFromGrid() throws Exception {
        Browser owner = new Browser(), friend = new Browser();
        signupAndLogin(owner, "owner9", "민지");
        String g = json(post(owner, "/api/groups", "{\"name\":\"저녁팟\"}").andExpect(status().isCreated())).get("id").asText();
        String code = json(post(owner, "/api/rooms", "{\"groupId\":\"" + g + "\"}")).get("code").asText();
        JsonNode first = view(owner, code);
        assertThat(first.get("menus")).noneMatch(m -> m.get("origin").asText().equals("RECENT"));   // 첫 이용
        join(friend, code, "준호");
        post(owner, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());

        List<JsonNode> korean = new ArrayList<>();
        for (JsonNode m : first.get("menus")) {
            if ("KOREAN".equals(m.get("displayCategory").asText(null)) && !m.get("slot").isNull()) korean.add(m);
        }
        korean.sort(Comparator.comparingInt(m -> m.get("slot").asInt()));
        JsonNode a = korean.get(0), b = korean.get(1), c = korean.get(2), d = korean.get(3);
        String url = "/api/rooms/" + code + "/phases/" + phaseId(owner, code) + "/ballots";
        post(owner, url, ids(a.get("id").asText(), b.get("id").asText(), d.get("id").asText())).andExpect(status().isCreated());
        post(friend, url, ids(a.get("id").asText(), c.get("id").asText())).andExpect(status().isCreated());
        String veto = "/api/rooms/" + code + "/phases/" + phaseId(owner, code) + "/ballots";
        post(owner, veto, "{\"vetoes\":[]}");
        post(friend, veto, "{\"vetoes\":[{\"menuId\":\"" + b.get("id").asText() + "\",\"reason\":\"CANNOT_EAT\"},"
                + "{\"menuId\":\"" + d.get("id").asText() + "\",\"reason\":\"PREFERENCE\"}]}");
        assertThat(view(owner, code).get("state").asText()).isEqualTo("CLOSED");   // a: 2점 단독

        JsonNode next = json(post(owner, "/api/rooms", "{\"groupId\":\"" + g + "\"}"));
        List<String> recent = new ArrayList<>();
        for (JsonNode m : next.get("menus")) if (m.get("origin").asText().equals("RECENT")) recent.add(m.get("name").asText());
        // a 2점, c 1점, d 0점(제안1 − 불호1), b는 절대 제외라 빠진다
        assertThat(recent).containsExactly(a.get("name").asText(), c.get("name").asText(), d.get("name").asText());
        Set<String> topFamilies = Set.of(a.get("family").asText(), c.get("family").asText(), d.get("family").asText());
        for (JsonNode m : next.get("menus")) {
            if (m.get("origin").asText().equals("DEFAULT")) assertThat(topFamilies).doesNotContain(m.get("family").asText(null));
        }
        assertThat(cards(next).get("KOREAN")).hasSize(12);   // 다른 계열로 채워 12칸 유지
    }

    private org.springframework.test.web.servlet.ResultActions putAs(Browser b, String url, String body) throws Exception {
        var req = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(body)
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf());
        if (b.session != null) req.session(b.session);
        if (b.guest != null) req.cookie(b.cookies());
        return mvc.perform(req);
    }
}
