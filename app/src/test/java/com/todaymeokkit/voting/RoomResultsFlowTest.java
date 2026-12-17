package com.todaymeokkit.voting;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.junit.jupiter.api.Test;

/**
 * 통합 결과 모델 (명세 §11, §11.1): 결과 화면 · 내 기록 · CSV가 같은 결과를 보여 주는지.
 * 유형: SINGLE / TIE_ENDED / ALL_ACCEPTED / JOINT_ACCEPTED / PARTIAL_ACCEPTED / UNDECIDED.
 */
@RequiresMySql
class RoomResultsFlowTest extends MySqlIntegrationTest {

    private record Room(String code, Browser[] p, Map<String, String> ids) {
        String id(String name) { return ids.get(name); }
    }

    private JsonNode view(Browser b, String code) throws Exception {
        return json(getAs(b, "/api/rooms/" + code));
    }

    private JsonNode result(Room r) throws Exception {
        return json(getAs(r.p()[0], "/api/rooms/" + r.code() + "/result")).get("result");
    }

    private void ballot(Room r, int person, String body) throws Exception {
        String phase = view(r.p()[person], r.code()).get("phaseId").asText();
        post(r.p()[person], "/api/rooms/" + r.code() + "/phases/" + phase + "/ballots", body);
    }

    private static String veto(String menuId, String reason) {
        return "{\"vetoes\":[{\"menuId\":\"" + menuId + "\",\"reason\":\"" + reason + "\"}]}";
    }

    /** 회원 방장 + 게스트들. i번째 사람이 names[i]를 하나씩 제안하고(없으면 빈 제안) 2차까지 진행한다. */
    private Room toVeto(int n, String... names) throws Exception {
        Browser[] p = new Browser[n];
        p[0] = new Browser();
        signupAndLogin(p[0], "host" + n + names.length, "민지");
        String code = createRoom(p[0], "민지");
        for (int i = 1; i < n; i++) {
            p[i] = new Browser();
            join(p[i], code, "친구" + i);
        }
        post(p[0], "/api/rooms/" + code + "/start", "{}");
        Map<String, String> ids = new HashMap<>();
        view(p[0], code).get("menus").forEach(m -> ids.putIfAbsent(m.get("name").asText(), m.get("id").asText()));
        Room r = new Room(code, p, ids);
        for (int i = 0; i < n; i++) {
            ballot(r, i, i < names.length ? "{\"menus\":[{\"menuId\":\"" + r.id(names[i]) + "\"}]}" : "{\"menus\":[]}");
        }
        return r;
    }

    private JsonNode history(Room r) throws Exception {
        for (JsonNode past : json(getAs(r.p()[0], "/api/me/rooms")).get("past")) {
            if (past.get("code").asText().equals(r.code())) return past;
        }
        throw new AssertionError("기록에 없음");
    }

    private String csv(Room r) throws Exception {
        byte[] bytes = getAs(r.p()[0], "/api/rooms/" + r.code() + "/result.csv").andReturn().getResponse().getContentAsByteArray();
        return new String(bytes, StandardCharsets.UTF_8);
    }

    @Test
    void singleDecisionIsTheSameEverywhere() throws Exception {
        Room r = toVeto(2, "스테이크", "서브웨이");
        ballot(r, 0, veto(r.id("서브웨이"), "CANNOT_EAT"));
        ballot(r, 1, "{\"vetoes\":[]}");
        JsonNode res = result(r);
        assertThat(res.get("type").asText()).isEqualTo("SINGLE");
        assertThat(res.get("method").asText()).isEqualTo("VETO_SINGLE");
        assertThat(res.get("members").asInt()).isEqualTo(2);
        assertThat(res.get("items")).hasSize(1);
        assertThat(res.get("items").get(0).get("name").asText()).isEqualTo("스테이크");
        assertThat(res.get("items").get(0).get("family").asBoolean()).isFalse();
        JsonNode past = history(r);
        assertThat(past.get("finalMenu").asText()).isEqualTo("스테이크");
        assertThat(past.get("resultType").asText()).isEqualTo("SINGLE");
        assertThat(csv(r)).contains("스테이크,true,0,0,true").contains("서브웨이,false,0,1,false");
    }

    @Test
    void tieEndedKeepsEveryTiedFamilyButDecidesNothing() throws Exception {
        Room r = toVeto(3, "스테이크", "서브웨이", "김치찌개");
        for (int i = 0; i < 3; i++) ballot(r, i, "{\"vetoes\":[]}");
        for (int i = 0; i < 3; i++) ballot(r, i, "{\"method\":\"END\"}");
        JsonNode res = result(r);
        assertThat(res.get("type").asText()).isEqualTo("TIE_ENDED");
        assertThat(res.get("method").isNull()).isTrue();
        assertThat(res.get("items")).extracting(i -> i.get("name").asText())
                .containsExactlyInAnyOrder("스테이크", "서브웨이", "김치찌개");
        JsonNode past = history(r);
        assertThat(past.get("resultType").asText()).isEqualTo("TIE_ENDED");
        assertThat(past.get("finalMenu").asText().split(" · ")).hasSize(3);
        assertThat(csv(r)).doesNotContain(",true\r\n");   // 공동 종료는 확정 메뉴가 아니다
    }

    @Test
    void failureThenNoAcceptanceIsUndecided() throws Exception {
        Room r = toVeto(2, "스테이크", "서브웨이");
        ballot(r, 0, veto(r.id("서브웨이"), "CANNOT_EAT"));
        ballot(r, 1, veto(r.id("스테이크"), "CANNOT_EAT"));
        ballot(r, 0, "{\"method\":\"END\"}");      // 재추천 여부 전원 투표 (명세 §9.4)
        ballot(r, 1, "{\"method\":\"END\"}");
        JsonNode res = result(r);
        assertThat(res.get("type").asText()).isEqualTo("UNDECIDED");
        assertThat(res.get("items")).isEmpty();
        assertThat(res.get("closeReason").asText()).isEqualTo("ALL_VETOED");
        assertThat(history(r).get("finalMenu").isNull()).isTrue();
    }

    /** 전원 수용 3개 이상이면 한국어 이름순 앞 2개만 공동 수용으로 남는다 (명세 §10.6). 전체 집계는 따로 보존. */
    @Test
    void threeUnanimousPicksKeepFirstTwoByName() throws Exception {
        Room r = toVeto(2, "스테이크", "서브웨이");
        ballot(r, 0, veto(r.id("서브웨이"), "CANNOT_EAT"));
        ballot(r, 1, veto(r.id("스테이크"), "CANNOT_EAT"));
        ballot(r, 0, "{\"method\":\"RETRY\"}");
        ballot(r, 1, "{\"method\":\"RETRY\"}");
        if ("REASONS".equals(view(r.p()[0], r.code()).get("state").asText())) {
            ballot(r, 0, "{}");
            ballot(r, 1, "{}");
        }
        JsonNode v = view(r.p()[0], r.code());
        assertThat(v.get("state").asText()).isEqualTo("RECOMMEND");
        List<String> three = new ArrayList<>();
        for (int i = 0; i < 3; i++) three.add(v.get("candidateIds").get(i).asText());
        Map<String, String> names = new HashMap<>();
        v.get("menus").forEach(m -> names.put(m.get("id").asText(), m.get("name").asText()));
        String body = "{\"recommendationIds\":[\"" + String.join("\",\"", three) + "\"]}";
        ballot(r, 0, body);
        ballot(r, 1, body);
        JsonNode res = result(r);
        assertThat(res.get("type").asText()).isEqualTo("JOINT_ACCEPTED");
        List<String> expected = three.stream().map(names::get).sorted().limit(2).toList();
        assertThat(res.get("items")).extracting(i -> i.get("name").asText()).containsExactlyElementsOf(expected);
        assertThat(res.get("items")).extracting(i -> i.get("accepted").asInt()).containsOnly(2);
        JsonNode full = json(getAs(r.p()[0], "/api/rooms/" + r.code() + "/result")).get("recommendation");
        assertThat(full.get("counts")).hasSizeGreaterThanOrEqualTo(3);   // 전체 후보 집계는 그대로
    }

    @Test
    void partialAcceptanceShowsRealCountOutOfFixedN() throws Exception {
        Room r = toVeto(2, "스테이크", "서브웨이");
        ballot(r, 0, veto(r.id("서브웨이"), "CANNOT_EAT"));
        ballot(r, 1, veto(r.id("스테이크"), "CANNOT_EAT"));
        ballot(r, 0, "{\"method\":\"RETRY\"}");
        ballot(r, 1, "{\"method\":\"RETRY\"}");
        ballot(r, 0, "{}");
        ballot(r, 1, "{}");
        JsonNode v = view(r.p()[0], r.code());
        assertThat(v.get("state").asText()).isEqualTo("RECOMMEND");
        String pick = v.get("candidateIds").get(0).asText();
        ballot(r, 0, "{\"recommendationIds\":[\"" + pick + "\"]}");
        ballot(r, 1, "{\"recommendationIds\":[]}");
        JsonNode res = result(r);
        assertThat(res.get("type").asText()).isEqualTo("PARTIAL_ACCEPTED");
        assertThat(res.get("items")).hasSize(1);
        assertThat(res.get("items").get(0).get("menuId").asText()).isEqualTo(pick);
        assertThat(res.get("items").get(0).get("accepted").asInt()).isEqualTo(1);
        assertThat(res.get("members").asInt()).isEqualTo(2);
        assertThat(history(r).get("resultType").asText()).isEqualTo("PARTIAL_ACCEPTED");
    }
}
