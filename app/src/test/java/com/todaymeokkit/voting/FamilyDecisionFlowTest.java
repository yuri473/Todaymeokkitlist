package com.todaymeokkit.voting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.util.*;
import org.junit.jupiter.api.Test;

/** 최초 판정의 계열 단위 집계 (명세 §9.2) — 카탈로그 그리드(tsv)의 펼치기 계열 파스타로 확인한다. */
@RequiresMySql
class FamilyDecisionFlowTest extends MySqlIntegrationTest {

    private record Room(String code, Browser[] p, List<String> pasta, String steak) {}

    private JsonNode view(Browser b, String code) throws Exception {
        return json(getAs(b, "/api/rooms/" + code));
    }

    private void ballot(Room r, int person, String body) throws Exception {
        String phase = view(r.p()[person], r.code()).get("phaseId").asText();
        post(r.p()[person], "/api/rooms/" + r.code() + "/phases/" + phase + "/ballots", body);
    }

    private static String menus(String... ids) {
        StringJoiner j = new StringJoiner(",", "{\"menus\":[", "]}");
        for (String id : ids) j.add("{\"menuId\":\"" + id + "\"}");
        return j.toString();
    }

    private static String vetoes(String reason, List<String> ids) {
        StringJoiner j = new StringJoiner(",", "{\"vetoes\":[", "]}");
        for (String id : ids) j.add("{\"menuId\":\"" + id + "\",\"reason\":\"" + reason + "\"}");
        return j.toString();
    }

    private Room start() throws Exception {
        Browser[] p = {new Browser(), new Browser(), new Browser()};
        String code = createRoom(p[0], "민지");
        join(p[1], code, "준호");
        join(p[2], code, "수아");
        post(p[0], "/api/rooms/" + code + "/start", "{}");
        List<JsonNode> pasta = new ArrayList<>();
        String steak = null;
        for (JsonNode m : view(p[0], code).get("menus")) {
            if ("pasta".equals(m.get("family").asText(null)) && !m.get("expandOrder").isNull()) pasta.add(m);
            if ("스테이크".equals(m.get("name").asText())) steak = m.get("id").asText();
        }
        pasta.sort(Comparator.comparingInt(m -> m.get("expandOrder").asInt()));
        assertThat(pasta).hasSizeGreaterThanOrEqualTo(2);
        return new Room(code, p, List.of(pasta.get(0).get("id").asText(), pasta.get(1).get("id").asText()), steak);
    }

    @Test
    void severalValidVariantsAreDecidedAsTheFamily() throws Exception {
        Room r = start();
        ballot(r, 0, menus(r.pasta().get(0)));
        ballot(r, 1, menus(r.pasta().get(1)));
        ballot(r, 2, menus());
        for (int i = 0; i < 3; i++) ballot(r, i, "{\"vetoes\":[]}");
        JsonNode v = view(r.p()[0], r.code());
        assertThat(v.get("state").asText()).isEqualTo("CLOSED");
        assertThat(v.get("decision").get("name").asText()).isEqualTo("파스타");
        assertThat(v.get("decision").get("nameEn").asText()).isEqualTo("Pasta");
        assertThat(v.get("decision").get("method").asText()).isEqualTo("FAMILY");
        assertThat(v.get("decision").get("menuIds")).extracting(JsonNode::asText)
                .containsExactlyInAnyOrderElementsOf(r.pasta());
        getAs(r.p()[1], "/api/rooms/" + r.code() + "/result")
                .andExpect(jsonPath("$.decision.name").value("파스타"))
                .andExpect(jsonPath("$.decision.menuIds.length()").value(2));
    }

    @Test
    void familyDislikeNeedsEveryValidVariantAndTiesShowFamilies() throws Exception {
        Room r = start();
        ballot(r, 0, menus(r.pasta().get(0)));
        ballot(r, 1, menus(r.pasta().get(1)));
        ballot(r, 2, menus(r.steak()));
        ballot(r, 0, "{\"vetoes\":[]}");
        ballot(r, 1, "{\"vetoes\":[]}");
        ballot(r, 2, vetoes("PREFERENCE", r.pasta()));   // 두 파스타 모두 별로 → 계열 불호 1
        JsonNode v = view(r.p()[2], r.code());
        // 파스타 U 2 − B 1 = 1, 스테이크 1 → 공동 최고 → 방식 투표
        assertThat(v.get("state").asText()).isEqualTo("CHOOSE");
        JsonNode tied = v.get("tiedFamilies");
        assertThat(tied).hasSize(2);
        JsonNode pasta = tied.get(0).get("name").asText().equals("파스타") ? tied.get(0) : tied.get(1);
        assertThat(pasta.get("menuIds")).hasSize(2);
        assertThat(pasta.get("support").asInt()).isEqualTo(2);
        assertThat(pasta.get("dislike").asInt()).isEqualTo(1);
        assertThat(pasta.get("net").asInt()).isEqualTo(1);
        assertThat(v.get("candidateIds")).hasSize(2);
    }

    @Test
    void partialDislikeOnlyLowersThatVariant() throws Exception {
        Room r = start();
        ballot(r, 0, menus(r.pasta().get(0)));
        ballot(r, 1, menus(r.pasta().get(1)));
        ballot(r, 2, menus(r.steak()));
        ballot(r, 0, "{\"vetoes\":[]}");
        ballot(r, 1, "{\"vetoes\":[]}");
        ballot(r, 2, vetoes("PREFERENCE", List.of(r.pasta().get(0))));  // 하나만 별로 → 계열 불호 아님
        JsonNode v = view(r.p()[0], r.code());
        assertThat(v.get("state").asText()).isEqualTo("CLOSED");     // 파스타 2 > 스테이크 1
        assertThat(v.get("decision").get("name").asText()).isEqualTo("파스타");
        assertThat(v.get("decision").get("menuIds")).hasSize(2);       // S = 0 변형도 유효
    }

    /** 검색·직접 입력으로 고른 카탈로그 메뉴도 그 계열로 집계된다 (그리드 밖 변형이 단독 계열이 되면 안 된다). */
    @Test
    void searchPickedVariantsJoinTheirCatalogFamily() throws Exception {
        Room r = start();
        String[] names = {"등심돈가스", "안심돈가스", "치즈돈가스"};
        for (int i = 0; i < 3; i++) {
            ballot(r, i, "{\"menus\":[{\"customName\":\"" + names[i] + "\",\"category\":\"JAPANESE\"}]}");
        }
        for (JsonNode m : view(r.p()[0], r.code()).get("menus")) {
            if (List.of(names).contains(m.get("name").asText())) assertThat(m.get("family").asText()).isEqualTo("tonkatsu");
        }
        for (int i = 0; i < 3; i++) ballot(r, i, "{\"vetoes\":[]}");
        JsonNode v = view(r.p()[0], r.code());
        assertThat(v.get("state").asText()).isEqualTo("CLOSED");
        assertThat(v.get("decision").get("method").asText()).isEqualTo("FAMILY");
        assertThat(v.get("decision").get("name").asText()).isEqualTo("돈가스");
        assertThat(v.get("decision").get("menuIds")).hasSize(3);
    }

    /** 카탈로그에 없는 직접 추가는 이름이 비슷해도 단독 계열 (CONTRACT §3.5, 명세 §9.2-2). */
    @Test
    void unknownCustomMenusStayAlone() throws Exception {
        Room r = start();
        ballot(r, 0, "{\"menus\":[{\"customName\":\"우리집돈가스\",\"category\":\"JAPANESE\"}]}");
        ballot(r, 1, "{\"menus\":[{\"customName\":\"엄마표돈가스\",\"category\":\"JAPANESE\"}]}");
        ballot(r, 2, menus());
        for (int i = 0; i < 3; i++) ballot(r, i, "{\"vetoes\":[]}");
        JsonNode v = view(r.p()[0], r.code());
        assertThat(v.get("state").asText()).isEqualTo("CHOOSE");
        assertThat(v.get("tiedFamilies")).extracting(f -> f.get("name").asText())
                .containsExactlyInAnyOrder("우리집돈가스", "엄마표돈가스");
    }
}
