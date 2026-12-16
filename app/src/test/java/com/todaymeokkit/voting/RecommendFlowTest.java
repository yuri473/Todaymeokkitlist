package com.todaymeokkit.voting;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.catalog.CatalogSnapshot;
import com.todaymeokkit.catalog.TsvCatalogReader;
import com.todaymeokkit.service.Recommender;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 최초 실패 → 재추천 전원 투표 → 이유 질문 → 이유 기반 추천 (명세 §9.4, §10.2~10.4).
 * 서버가 낸 추천 그룹·카드가 같은 입력으로 직접 돌린 참조 이식(Recommender, 승인 설정)과 같은지 본다.
 */
@RequiresMySql
class RecommendFlowTest extends MySqlIntegrationTest {
    static final CatalogSnapshot SNAPSHOT = TsvCatalogReader.fromClasspath("catalog");

    private record Room(String code, Browser[] p) {}

    private JsonNode view(Room r, int person) throws Exception {
        return json(getAs(r.p()[person], "/api/rooms/" + r.code()));
    }

    private ResultActions ballot(Room r, int person, String body) throws Exception {
        String phase = view(r, person).get("phaseId").asText();
        return post(r.p()[person], "/api/rooms/" + r.code() + "/phases/" + phase + "/ballots", body);
    }

    private String id(Room r, String name) throws Exception {
        for (JsonNode m : view(r, 0).get("menus")) if (m.get("name").asText().equals(name)) return m.get("id").asText();
        throw new AssertionError("no menu " + name);
    }

    private static String key(String nameKo) {
        return SNAPSHOT.menus().stream().filter(m -> m.nameKo().equals(nameKo)).findFirst().orElseThrow().catalogKey();
    }

    /** 두 명이 서로의 제안을 절대 제외해 실패한 방 (참조 시나리오 two(): a는 a메뉴 제안, b는 b메뉴 제안). */
    private Room failed(String a, String b) throws Exception {
        Browser[] p = {new Browser(), new Browser()};
        String code = createRoom(p[0], "민지");
        join(p[1], code, "준호");
        post(p[0], "/api/rooms/" + code + "/start", "{}");
        Room r = new Room(code, p);
        ballot(r, 0, "{\"menus\":[{\"customName\":\"" + a + "\",\"category\":\"KOREAN\"}]}").andExpect(status().isCreated());
        ballot(r, 1, "{\"menus\":[{\"customName\":\"" + b + "\",\"category\":\"KOREAN\"}]}").andExpect(status().isCreated());
        ballot(r, 0, "{\"vetoes\":[{\"menuId\":\"" + id(r, b) + "\",\"reason\":\"CANNOT_EAT\"}]}");
        ballot(r, 1, "{\"vetoes\":[{\"menuId\":\"" + id(r, a) + "\",\"reason\":\"CANNOT_EAT\"}]}")
                .andExpect(jsonPath("$.state").value("FAILED"))
                .andExpect(jsonPath("$.phase.kind").value("RETRY"));
        return r;
    }

    private long roomId(Room r) {
        return jdbc.queryForObject("SELECT id FROM battle_room WHERE code = ?", Long.class, r.code());
    }

    /** 서버 추천 그룹을 (kind:tag → 카드 이름) 순서 목록으로. */
    private static List<String> serverGroups(JsonNode v) {
        List<String> out = new ArrayList<>();
        Map<String, String> names = new HashMap<>();
        v.get("menus").forEach(m -> names.put(m.get("id").asText(), m.get("name").asText()));
        for (JsonNode g : v.get("recommendation").get("groups")) {
            StringJoiner cards = new StringJoiner(",");
            g.get("cards").forEach(c -> cards.add(names.get(c.get("menuId").asText())));
            out.add(g.get("kind").asText() + ":" + g.get("tag").asText() + "=" + cards);
        }
        return out;
    }

    private static List<String> expectedGroups(Recommender.Result result) {
        return result.groups().stream().map(g -> g.kind() + ":" + g.tag() + "="
                + String.join(",", g.menus().stream().map(Recommender.Card::name).toList())).toList();
    }

    @Test
    void retryTieFavorsRecommendationAndCardsFollowReferencePolicy() throws Exception {
        Room r = failed("삼겹살", "물냉면");
        JsonNode f = view(r, 0);
        assertThat(Instant.parse(f.get("phaseDueAt").asText())).isEqualTo(clock.instant().plusSeconds(30));
        ballot(r, 0, "{\"method\":\"RETRY\"}");
        ballot(r, 1, "{\"method\":\"END\"}").andExpect(jsonPath("$.state").value("REASONS"));  // 1:1 동률은 재추천

        // 내 질문만 보인다: 절대 제외 → 본인 제안 순. 준호에게는 삼겹살(절대 제외)의 실제 부정 이유가 표시 순서대로 나온다.
        JsonNode q = view(r, 1).get("reasonQuestions");
        assertThat(q).extracting(x -> x.get("name").asText() + "/" + x.get("opinion").asText())
                .containsExactly("삼겹살/EXCLUDE", "물냉면/PROPOSAL");
        assertThat(q.get(0).get("name").asText()).isEqualTo("삼겹살");
        assertThat(q.get(0).get("opinion").asText()).isEqualTo("EXCLUDE");
        assertThat(q.get(0).get("options")).extracting(o -> o.get("reasonId").asText())
                .containsExactly("hearty_negative", "self_cooking_negative", "odor_transfer_negative");
        assertThat(q.get(0).toString()).doesNotContain("tag").doesNotContain("score");
        assertThat(view(r, 0).get("reasonQuestions").get(0).get("name").asText()).isEqualTo("물냉면");

        String pork = id(r, "삼겹살");
        String noodle = id(r, "물냉면");
        // 배정되지 않은 메뉴·보기에 없는 이유·추가 체크가 없는 이유의 강한 조건은 거절
        ballot(r, 1, "{\"answers\":[{\"menuId\":\"" + noodle + "\",\"reasons\":[\"hearty_negative\"]}]}").andExpect(status().isBadRequest());
        ballot(r, 1, "{\"answers\":[{\"menuId\":\"" + pork + "\",\"reasons\":[\"spicy_negative\"]}]}").andExpect(status().isBadRequest());
        ballot(r, 1, "{\"answers\":[{\"menuId\":\"" + pork + "\",\"reasons\":[\"hearty_negative\"],\"strict\":[\"hearty_negative\"]}]}")
                .andExpect(status().isBadRequest());
        ballot(r, 1, "{\"answers\":[{\"menuId\":\"" + pork + "\",\"reasons\":[\"odor_transfer_negative\",\"hearty_negative\",\"self_cooking_negative\"]}]}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.myBallot.answers[0].reasons[0]").value("hearty_negative")); // 표시 순서로 저장
        ballot(r, 0, "{}").andExpect(jsonPath("$.state").value("RECOMMEND"));

        // 참조 시나리오 light_desire와 같은 입력을 승인 설정(이 방의 회차 키)으로 직접 계산한 결과와 같아야 한다
        List<Recommender.Person> people = List.of(
                new Recommender.Person(view(r, 0).get("self").get("participantId").asText(), List.of(key("삼겹살")), List.of(),
                        List.of(key("물냉면")), Map.of(), Map.of(), Map.of(), true),
                new Recommender.Person(view(r, 1).get("self").get("participantId").asText(), List.of(key("물냉면")), List.of(),
                        List.of(key("삼겹살")), Map.of(key("삼겹살"), List.of("hearty_negative", "self_cooking_negative", "odor_transfer_negative")),
                        Map.of(), Map.of(), true));
        Recommender.Result expected = new Recommender(SNAPSHOT, false)
                .recommend(people, Recommender.Config.approved("room-" + roomId(r) + "-recommend-1"));
        JsonNode v = view(r, 0);
        assertThat(serverGroups(v)).isEqualTo(expectedGroups(expected)).isNotEmpty();
        assertThat(v.get("recommendation").get("groups").get(0).get("title").asText()).isEqualTo(expected.groups().get(0).title());
        assertThat(v.get("candidateIds")).extracting(JsonNode::asText).doesNotContain(pork, noodle);
        assertThat(v.get("candidateIds").size()).isEqualTo(expected.cardKeys().size());

        // 새로고침해도 같은 카드 (저장된 결과)
        assertThat(serverGroups(view(r, 1))).isEqualTo(serverGroups(v));
    }

    @Test
    void strictCheckOnlyFromExclusionBecomesStrongAvoidance() throws Exception {
        Room r = failed("물냉면", "훠궈");
        ballot(r, 0, "{\"method\":\"RETRY\"}");
        ballot(r, 1, "{\"method\":\"RETRY\"}").andExpect(jsonPath("$.state").value("REASONS"));
        JsonNode q = view(r, 0).get("reasonQuestions").get(0);
        assertThat(q.get("name").asText()).isEqualTo("훠궈");
        JsonNode spicy = null;
        for (JsonNode o : q.get("options")) if (o.get("reasonId").asText().equals("spicy_negative")) spicy = o;
        assertThat(spicy.get("strictLabel").asText()).isEqualTo("매운 메뉴는 피하고 싶어요");
        String hotpot = id(r, "훠궈");
        // 추가 체크는 부모 이유를 고를 때만
        ballot(r, 0, "{\"answers\":[{\"menuId\":\"" + hotpot + "\",\"reasons\":[],\"strict\":[\"spicy_negative\"]}]}").andExpect(status().isBadRequest());
        ballot(r, 0, "{\"answers\":[{\"menuId\":\"" + hotpot + "\",\"reasons\":[\"spicy_negative\"],\"strict\":[\"spicy_negative\"]}]}").andExpect(status().isCreated());
        ballot(r, 1, "{}").andExpect(jsonPath("$.state").value("RECOMMEND"));

        List<Recommender.Person> people = List.of(
                new Recommender.Person(view(r, 0).get("self").get("participantId").asText(), List.of(key("물냉면")), List.of(),
                        List.of(key("훠궈")), Map.of(key("훠궈"), List.of("spicy_negative")), Map.of(key("훠궈"), List.of("spicy_negative")), Map.of(), true),
                new Recommender.Person(view(r, 1).get("self").get("participantId").asText(), List.of(key("훠궈")), List.of(),
                        List.of(key("물냉면")), Map.of(), Map.of(), Map.of(), true));
        Recommender rec = new Recommender(SNAPSHOT, false);
        Recommender.Result expected = rec.recommend(people, Recommender.Config.approved("room-" + roomId(r) + "-recommend-1"));
        JsonNode v = view(r, 0);
        assertThat(serverGroups(v)).isEqualTo(expectedGroups(expected));
        assertThat(expected.groups().get(0).kind()).isEqualTo("v");           // 강한 회피가 먼저
        for (String k : expected.cardKeys()) assertThat(rec.present(k, "spicy")).isFalse();
    }

    @Test
    void noRetryVoteWithin30sEndsUndecided() throws Exception {
        Room r = failed("삼겹살", "물냉면");
        clock.advance(Duration.ofSeconds(29));
        assertThat(view(r, 0).get("state").asText()).isEqualTo("FAILED");
        clock.advance(Duration.ofSeconds(1));
        getAs(r.p()[0], "/api/rooms/" + r.code())
                .andExpect(jsonPath("$.state").value("CLOSED"))
                .andExpect(jsonPath("$.closeReason").value("ALL_VETOED"));
    }

    @Test
    void moreEndVotesEndTheRoom() throws Exception {
        Room r = failed("삼겹살", "물냉면");
        ballot(r, 0, "{\"method\":\"END\"}");
        post(r.p()[0], "/api/rooms/" + r.code() + "/phases/" + view(r, 0).get("phaseId").asText() + "/close", "{\"confirm\":true}")
                .andExpect(jsonPath("$.state").value("CLOSED"))
                .andExpect(jsonPath("$.closeReason").value("ALL_VETOED"));
    }
}
