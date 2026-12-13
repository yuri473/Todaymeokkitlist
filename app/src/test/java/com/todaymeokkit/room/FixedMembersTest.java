package com.todaymeokkit.room;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.time.Duration;
import org.junit.jupiter.api.Test;

/**
 * 고정 참가자 N (명세 §5, 인수 D-06): 시작할 때의 참가자 집합이 그 방의 분모다.
 * 시작 후 신규 입장은 막고 재접속은 허용하며, 접속이 끊기거나 응답하지 않아도 분모를 줄이지 않는다.
 * 분모는 '병합되지 않은 자리' 수다. 시작 후 자리가 줄어드는 유일한 경우는 같은 사람의 게스트 자리가
 * 계정 자리로 합쳐질 때이고(한 사람이 두 번 세어지던 것을 바로잡음), AccountFlowTest가 다룬다.
 */
@RequiresMySql
class FixedMembersTest extends MySqlIntegrationTest {

    private JsonNode view(Browser b, String code) throws Exception {
        return json(getAs(b, "/api/rooms/" + code));
    }

    private String ballotUrl(Browser b, String code) throws Exception {
        return "/api/rooms/" + code + "/phases/" + view(b, code).get("phaseId").asText() + "/ballots";
    }

    /** 방 후보의 첫 메뉴 하나를 제안 (메뉴 구성과 무관하게). */
    private String firstMenu(Browser b, String code) throws Exception {
        return "{\"menus\":[{\"menuId\":\"" + view(b, code).get("menus").get(0).get("id").asText() + "\"}]}";
    }

    @Test
    void offlineMemberStaysInDenominatorUntilHostClosesEarly() throws Exception {
        Browser host = new Browser(), b = new Browser(), away = new Browser();
        String code = createRoom(host, "민지");
        join(b, code, "준호");
        join(away, code, "수아");
        post(host, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk())
                .andExpect(jsonPath("$.participantCount").value(3));

        // 수아는 응답 없이 접속이 끊긴다 (heartbeat 없음, 온라인 창 45초를 훨씬 넘김)
        clock.advance(Duration.ofMinutes(5));
        post(host, "/api/rooms/" + code + "/heartbeat", null);
        post(b, "/api/rooms/" + code + "/heartbeat", null);
        post(host, ballotUrl(host, code), firstMenu(host, code)).andExpect(status().isCreated());
        post(b, ballotUrl(b, code), "{\"menus\":[]}").andExpect(status().isCreated());

        JsonNode v = view(host, code);
        assertThat(v.get("state").asText()).isEqualTo("SUGGEST");      // 2/3: 전원 제출이 아니므로 그대로
        assertThat(v.get("participantCount").asInt()).isEqualTo(3);   // 끊긴 사람도 분모에 남는다
        assertThat(v.get("submittedCount").asInt()).isEqualTo(2);
        JsonNode awayRow = null;
        for (JsonNode m : v.get("members")) if (m.get("nickname").asText().equals("수아")) awayRow = m;
        assertThat(awayRow.get("online").asBoolean()).isFalse();
        assertThat(awayRow.get("submitted").asBoolean()).isFalse();

        // 방장만, 확인을 받고서만 조기 마감할 수 있다 (미제출 의견은 반영되지 않음)
        String close = "/api/rooms/" + code + "/phases/" + v.get("phaseId").asText() + "/close";
        post(b, close, "{\"confirm\":true}").andExpect(status().isForbidden());
        post(host, close, "{\"confirm\":false}").andExpect(status().isBadRequest());
        post(host, close, "{\"confirm\":true}").andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("VETO"))
                .andExpect(jsonPath("$.participantCount").value(3)); // 다음 단계도 같은 N
    }

    @Test
    void reconnectingMemberIsCountedAndPhaseClosesWhenAllSubmit() throws Exception {
        Browser host = new Browser(), b = new Browser(), away = new Browser();
        String code = createRoom(host, "민지");
        join(b, code, "준호");
        join(away, code, "수아");
        post(host, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());
        clock.advance(Duration.ofMinutes(5));
        post(host, ballotUrl(host, code), firstMenu(host, code)).andExpect(status().isCreated());
        post(b, ballotUrl(b, code), "{\"menus\":[]}").andExpect(status().isCreated());

        // 같은 브라우저(게스트 쿠키)로 돌아오면 원래 자리로 복귀하고, 새 사람으로 세지 않는다
        join(away, code, "수아").andExpect(status().isOk());
        assertThat(view(away, code).get("participantCount").asInt()).isEqualTo(3);
        post(away, ballotUrl(away, code), "{\"menus\":[]}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.state").value("VETO"));
    }

    @Test
    void newPeopleCannotJoinAfterStartAndHostChangeKeepsN() throws Exception {
        Browser host = new Browser(), b = new Browser(), late = new Browser();
        String code = createRoom(host, "민지");
        clock.advance(Duration.ofSeconds(1));
        join(b, code, "준호");
        post(host, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());
        join(late, code, "늦은사람").andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ROOM_ALREADY_STARTED"));

        // 방장이 떠나 다른 사람이 넘겨받아도 방장 자리는 분모에 남는다
        clock.advance(Duration.ofSeconds(125));
        post(b, "/api/rooms/" + code + "/heartbeat", null);
        post(b, "/api/rooms/" + code + "/host-claims", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.self.host").value(true))
                .andExpect(jsonPath("$.participantCount").value(2));
        post(b, ballotUrl(b, code), firstMenu(b, code)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.state").value("SUGGEST")); // 1/2
    }
}
