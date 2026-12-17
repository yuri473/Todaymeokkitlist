package com.todaymeokkit.group;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 인수 테스트 T13 (명세 §5, §11): 메뉴 목록·모임. */
@RequiresMySql
class GroupFlowTest extends MySqlIntegrationTest {

    private ResultActions put(Browser b, String url, String body) throws Exception {
        MockHttpServletRequestBuilder req = MockMvcRequestBuilders.put(url).with(csrf())
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON).content(body);
        if (b.session != null) req.session(b.session);
        if (b.guest != null) req.cookie(b.cookies());
        return mvc.perform(req);
    }

    private ResultActions delete(Browser b, String url) throws Exception {
        MockHttpServletRequestBuilder req = MockMvcRequestBuilders.delete(url).with(csrf());
        if (b.session != null) req.session(b.session);
        return mvc.perform(req);
    }

    private String createGroup(Browser owner, String name) throws Exception {
        return json(post(owner, "/api/groups", "{\"name\":\"" + name + "\"}").andExpect(status().isCreated())).get("id").asText();
    }

    private String invite(Browser owner, String groupId) throws Exception {
        return json(post(owner, "/api/groups/" + groupId + "/invites", null).andExpect(status().isCreated())).get("token").asText();
    }

    private List<String> menuIds(JsonNode detail) {
        List<String> ids = new ArrayList<>();
        detail.get("menus").forEach(m -> ids.add(m.get("menuId").asText()));
        return ids;
    }

    private String idsJson(List<String> ids) {
        return "{\"menuIds\":[" + String.join(",", ids.stream().map(i -> "\"" + i + "\"").toList()) + "]}";
    }

    /** owner(계정)가 목록으로 방을 만들고 guest가 들어와, owner 제안(customs)만으로 진행해 하나 남기고 끝낸다. */
    private String finishRoom(Browser owner, String groupId, String... customs) throws Exception {
        String code = json(post(owner, "/api/rooms", "{\"groupId\":\"" + groupId + "\"}").andExpect(status().isCreated())).get("code").asText();
        Browser guest = new Browser();
        join(guest, code, "손님");
        post(owner, "/api/rooms/" + code + "/start", "{}").andExpect(status().isOk());
        String phase = json(getAs(owner, "/api/rooms/" + code)).get("phaseId").asText();
        List<String> choices = new ArrayList<>();
        for (String c : customs) choices.add("{\"customName\":\"" + c + "\",\"category\":\"OTHER\"}");
        post(owner, "/api/rooms/" + code + "/phases/" + phase + "/ballots", "{\"menus\":[" + String.join(",", choices) + "]}");
        post(guest, "/api/rooms/" + code + "/phases/" + phase + "/ballots",
                "{\"menus\":[" + (choices.isEmpty() ? "" : choices.get(0)) + "]}"); // 같은 방 중복 제안
        JsonNode veto = json(getAs(owner, "/api/rooms/" + code));
        phase = veto.get("phaseId").asText();
        List<String> cands = new ArrayList<>();
        veto.get("candidateIds").forEach(x -> cands.add(x.asText()));
        // 손님은 자기가 제안한 첫 메뉴만 남기고 나머지를 뺀다 (후보 순서는 그리드 칸에 따라 달라진다)
        List<String> own = new ArrayList<>();
        json(getAs(guest, "/api/rooms/" + code)).get("mySuggestions").forEach(x -> own.add(x.asText()));
        StringBuilder vetoes = new StringBuilder();
        for (String cand : cands) {
            if (own.contains(cand) || (own.isEmpty() && cand.equals(cands.get(0)))) continue;
            if (vetoes.length() > 0) vetoes.append(',');
            vetoes.append("{\"menuId\":\"").append(cand).append("\",\"reason\":\"PREFERENCE\"}");
        }
        post(owner, "/api/rooms/" + code + "/phases/" + phase + "/ballots", "{\"vetoes\":[]}");
        post(guest, "/api/rooms/" + code + "/phases/" + phase + "/ballots", "{\"vetoes\":[" + vetoes + "]}");
        assertThat(json(getAs(owner, "/api/rooms/" + code)).get("state").asText()).isEqualTo("CLOSED");
        return code;
    }

    private static List<String> origins(JsonNode room) {
        List<String> out = new ArrayList<>();
        room.get("menus").forEach(m -> out.add(m.get("origin").asText()));
        return out;
    }

    private static List<String> namesOf(JsonNode room, String origin) {
        List<String> out = new ArrayList<>();
        room.get("menus").forEach(m -> { if (m.get("origin").asText().equals(origin)) out.add(m.get("name").asText()); });
        return out;
    }

    /** 모임 목록 순서대로, 방의 다른 후보(그리드·CSV)와 이름이 겹치지 않는 메뉴. */
    private List<String> groupNamesNotOnGrid(Browser owner, String g, JsonNode room) throws Exception {
        List<String> taken = new ArrayList<>();
        room.get("menus").forEach(m -> { if (!m.get("origin").asText().equals("GROUP")) taken.add(m.get("name").asText()); });
        List<String> out = new ArrayList<>();
        json(getAs(owner, "/api/groups/" + g)).get("menus").forEach(m -> {
            if (!taken.contains(m.get("name").asText())) out.add(m.get("name").asText());
        });
        return out;
    }

    @Test
    void createInviteRotateAndJoin() throws Exception {
        Browser owner = new Browser(), friend = new Browser(), late = new Browser();
        signupAndLogin(owner, "owner1", "민지");
        signupAndLogin(friend, "friend1", "준호");
        signupAndLogin(late, "friend2", "수아");
        String g = createGroup(owner, "동아리용");
        JsonNode d = json(getAs(owner, "/api/groups/" + g));
        assertThat(d.get("menus").size()).isEqualTo(20); // 대표 20개로 시작
        assertThat(d.get("members").get(0).get("owner").asBoolean()).isTrue();

        String t1 = invite(owner, g);
        post(friend, "/api/group-invites/accept", "{\"token\":\"" + t1 + "\"}").andExpect(status().isCreated());
        post(friend, "/api/group-invites/accept", "{\"token\":\"" + t1 + "\"}").andExpect(status().isOk()); // 기존 200
        String t2 = invite(owner, g); // 재발급 → 이전 토큰 즉시 무효
        post(late, "/api/group-invites/accept", "{\"token\":\"" + t1 + "\"}").andExpect(status().isNotFound());
        post(late, "/api/group-invites/accept", "{\"token\":\"" + t2 + "\"}").andExpect(status().isCreated());
        post(friend, "/api/groups/" + g + "/invites", null).andExpect(status().isForbidden()); // 소유자만

        // 비로그인으로 초대 링크를 열면 로그인으로 → 로그인 후 원래 링크로
        Browser guest = new Browser();
        getAs(guest, "/group-invites/" + t2).andExpect(status().is3xxRedirection()).andExpect(redirectedUrlPattern("**/login"));
        Browser newcomer = new Browser();
        newcomer.session = new org.springframework.mock.web.MockHttpSession();
        getAs(newcomer, "/group-invites/" + t2); // 요청 저장
        signupAndLogin(newcomer, "newbie", "새친구");
        assertThat(login(newcomer, "newbie", "password-123").getResponse().getRedirectedUrl()).isNotNull();
        getAs(newcomer, "/group-invites/" + t2).andExpect(status().isOk()).andExpect(view().name("groups/invite"));
        mvc.perform(MockMvcRequestBuilders.post("/group-invites/" + t2).with(csrf()).session(newcomer.session))
                .andExpect(redirectedUrl("/groups/" + g));
        assertThat(json(getAs(owner, "/api/groups/" + g)).get("members").size()).isEqualTo(4);
    }

    @Test
    void onlyOwnerEditsExactlyTwentyAndRoomsKeepTheirCopy() throws Exception {
        Browser owner = new Browser(), member = new Browser(), outsider = new Browser();
        signupAndLogin(owner, "owner1", "민지");
        signupAndLogin(member, "member1", "준호");
        signupAndLogin(outsider, "outsider", "외부인");
        String g = createGroup(owner, "가족용");
        post(member, "/api/group-invites/accept", "{\"token\":\"" + invite(owner, g) + "\"}");
        List<String> ids = menuIds(json(getAs(owner, "/api/groups/" + g)));

        // 멤버가 이 목록으로 방을 만든다 (외부인은 불가)
        JsonNode room = json(post(member, "/api/rooms", "{\"groupId\":\"" + g + "\"}").andExpect(status().isCreated()));
        assertThat(room.get("groupId").asText()).isEqualTo(g);
        // v1.1: 기본 그리드는 그대로, 모임 메뉴는 그리드에 없는 것만 GROUP 행으로 덧붙는다 (명세 §7.1, 같은 메뉴는 한 번)
        assertThat(origins(room)).contains("DEFAULT", "GROUP");
        assertThat(namesOf(room, "GROUP")).isEqualTo(groupNamesNotOnGrid(owner, g, room));
        post(outsider, "/api/rooms", "{\"groupId\":\"" + g + "\"}").andExpect(status().isForbidden());
        getAs(outsider, "/api/groups/" + g).andExpect(status().isNotFound());

        // 소유자만, 정확히 20개, 중복 없음
        String gimbap = ids.get(1);
        List<String> changed = new ArrayList<>(ids);
        String extra = json(getAs(owner, "/api/menus?q=피자")).get(0).get("id").asText();
        put(member, "/api/groups/" + g + "/menus", idsJson(ids)).andExpect(status().isForbidden());
        put(owner, "/api/groups/" + g + "/menus", idsJson(ids.subList(0, 19))).andExpect(status().isBadRequest());
        changed.set(0, gimbap);
        put(owner, "/api/groups/" + g + "/menus", idsJson(changed)).andExpect(status().isBadRequest()); // 중복
        changed = new ArrayList<>(ids);
        changed.set(0, ids.get(13)); changed.set(13, ids.get(0)); // 순서 바꾸기
        put(owner, "/api/groups/" + g + "/menus", idsJson(changed)).andExpect(status().isOk())
                .andExpect(jsonPath("$.menus[0].menuId").value(ids.get(13)));
        assertThat(extra).isNotEmpty();

        // 이미 만든 방의 메뉴는 목록 편집 영향 없음
        JsonNode same = json(getAs(member, "/api/rooms/" + room.get("code").asText()));
        assertThat(namesOf(same, "GROUP")).isEqualTo(namesOf(room, "GROUP"));
    }

    @Test
    void lobbySettingsSwitchListKeepsCsv() throws Exception {
        Browser owner = new Browser();
        signupAndLogin(owner, "owner1", "민지");
        String g = createGroup(owner, "목록");
        List<String> ids = menuIds(json(getAs(owner, "/api/groups/" + g)));
        // 목록 첫 칸을 카탈로그 밖 메뉴로 바꿀 수는 없으니, 순서만 뒤집어 구분
        java.util.Collections.reverse(ids);
        put(owner, "/api/groups/" + g + "/menus", idsJson(ids)).andExpect(status().isOk());

        String code = json(post(owner, "/api/rooms", "{}")).get("code").asText();
        mvc.perform(MockMvcRequestBuilders.multipart("/api/rooms/" + code + "/menu-imports")
                .file(new org.springframework.mock.web.MockMultipartFile("file", "m.csv", "text/csv",
                        "name,category\n우리동네마라샹궈,CHINESE\n".getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .with(csrf()).session(owner.session)).andExpect(status().isCreated());
        int gridAndCsv = json(getAs(owner, "/api/rooms/" + code)).get("menus").size();
        JsonNode withGroup = json(put(owner, "/api/rooms/" + code + "/settings",
                "{\"title\":\"민지님의 메뉴 고르기\",\"groupId\":\"" + g + "\"}")
                .andExpect(jsonPath("$.groupId").value(g)));
        List<String> groupRows = namesOf(withGroup, "GROUP");
        assertThat(groupRows).isEqualTo(groupNamesNotOnGrid(owner, g, withGroup)); // 목록 순서(뒤집힘)
        assertThat(groupRows).isNotEmpty();
        assertThat(withGroup.get("menus").size()).isEqualTo(gridAndCsv + groupRows.size()); // 그리드·CSV 유지
        JsonNode back = json(put(owner, "/api/rooms/" + code + "/settings", "{\"title\":\"민지님의 메뉴 고르기\",\"groupId\":null}")
                .andExpect(jsonPath("$.groupId").doesNotExist()));
        assertThat(namesOf(back, "GROUP")).isEmpty();
        assertThat(back.get("menus").size()).isEqualTo(gridAndCsv);
        assertThat(namesOf(back, "CSV")).containsExactly("우리동네마라샹궈");
        put(owner, "/api/rooms/" + code + "/settings", "{\"title\":\"새 제목\"}") // groupId 생략 → 그대로
                .andExpect(jsonPath("$.title").value("새 제목")).andExpect(jsonPath("$.menus.length()").value(gridAndCsv));
    }

    @Test
    void sharedHistoryHidesRoomDetailsAndLeaveRemovesAccess() throws Exception {
        Browser owner = new Browser(), member = new Browser();
        signupAndLogin(owner, "owner1", "민지");
        signupAndLogin(member, "member1", "준호");
        String g = createGroup(owner, "동아리용");
        String code = finishRoom(owner, g, "마라샹궈");
        // 가입 전 기록도 날짜·최종 메뉴로 보인다
        post(member, "/api/group-invites/accept", "{\"token\":\"" + invite(owner, g) + "\"}");
        JsonNode h = json(getAs(member, "/api/groups/" + g)).get("history").get(0);
        assertThat(h.get("finalMenu").asText()).isEqualTo("마라샹궈");
        assertThat(h.get("code").isNull()).isTrue();            // 당시 참여자가 아니면 방 링크 없음
        getAs(member, "/api/rooms/" + code).andExpect(status().isConflict()); // 종료 방: 비참여자에게는 종료 안내만
        getAs(member, "/api/rooms/" + code + "/result").andExpect(status().isConflict());
        assertThat(json(getAs(owner, "/api/groups/" + g)).get("history").get(0).get("code").asText()).isEqualTo(code);

        // 탈퇴하면 즉시 접근 불가, 직접 참여한 방은 내 기록에 남는다
        String memberRoom = json(post(member, "/api/rooms", "{\"groupId\":\"" + g + "\"}")).get("code").asText();
        String memberId = jdbc.queryForObject("SELECT id FROM app_user WHERE username='member1'", String.class);
        String ownerId = jdbc.queryForObject("SELECT id FROM app_user WHERE username='owner1'", String.class);
        delete(owner, "/api/groups/" + g + "/members/" + ownerId).andExpect(status().isConflict()); // 소유자 탈퇴 제한
        delete(member, "/api/groups/" + g + "/members/" + memberId).andExpect(status().isNoContent());
        getAs(member, "/api/groups/" + g).andExpect(status().isNotFound());
        assertThat(json(getAs(member, "/api/me/rooms")).get("active").get(0).get("code").asText()).isEqualTo(memberRoom);
    }

    /**
     * 개인 숨김 (명세 §11.4): 내 목록·개인 CSV에서만 빠지고 모임 공유 기록과 다른 참가자의 기록은 그대로다. 되돌릴 수 있다.
     * 모임 기록에는 실제 참여 회원과 게스트 수만 보인다 (§11.3). 내 기록의 모임은 탈퇴하면 이름만 남는다.
     */
    @Test
    void personalHideAffectsOnlyMyHistoryAndGroupShowsActualPeople() throws Exception {
        Browser owner = new Browser(), member = new Browser();
        signupAndLogin(owner, "owner7", "민지");
        signupAndLogin(member, "member7", "준호");
        String g = createGroup(owner, "점심팟");
        post(member, "/api/group-invites/accept", "{\"token\":\"" + invite(owner, g) + "\"}");
        String code = finishRoom(owner, g, "마라샹궈");

        JsonNode h = json(getAs(owner, "/api/groups/" + g)).get("history").get(0);
        assertThat(h.get("people").toString()).isEqualTo("[\"민지\"]");   // 가입했지만 참여하지 않은 준호는 없다
        assertThat(h.get("guests").asInt()).isEqualTo(1);
        JsonNode mine = json(getAs(owner, "/api/me/rooms")).get("past").get(0);
        assertThat(mine.get("group").get("name").asText()).isEqualTo("점심팟");
        assertThat(mine.get("group").get("member").asBoolean()).isTrue();

        put(owner, "/api/me/rooms/" + code + "/hidden", "{}").andExpect(status().isNoContent());
        assertThat(json(getAs(owner, "/api/me/rooms")).get("past")).isEmpty();
        getAs(owner, "/api/me/rooms/" + code + "/result.csv").andExpect(status().isNotFound());
        assertThat(json(getAs(owner, "/api/groups/" + g)).get("history")).hasSize(1);   // 공유 원본 유지
        assertThat(json(getAs(member, "/api/groups/" + g)).get("history")).hasSize(1);
        put(member, "/api/me/rooms/" + code + "/hidden", "{}").andExpect(status().isNotFound());   // 비참여자

        delete(owner, "/api/me/rooms/" + code + "/hidden").andExpect(status().isNoContent());
        assertThat(json(getAs(owner, "/api/me/rooms")).get("past")).hasSize(1);
        getAs(owner, "/api/me/rooms/" + code + "/result.csv").andExpect(status().isOk());

        // 진행 중인 방은 숨길 수 없다
        String open = json(post(owner, "/api/rooms", "{\"groupId\":\"" + g + "\"}")).get("code").asText();
        put(owner, "/api/me/rooms/" + open + "/hidden", "{}").andExpect(status().isConflict());
    }

    @Test
    void recommendationsFromRecentFiveAndApply() throws Exception {
        Browser owner = new Browser();
        signupAndLogin(owner, "owner1", "민지");
        String g = createGroup(owner, "동아리용");
        finishRoom(owner, g, "마라샹궈", "텐동");   // 같은 방에서 두 사람이 마라샹궈 → 1회
        finishRoom(owner, g, "마라샹궈", "텐동");
        finishRoom(owner, g, "부리토");            // 1회뿐 → 추천 아님
        finishRoom(owner, g, "피자");              // 이미 목록에 있음 → 추천 아님
        finishRoom(owner, g, "피자");
        JsonNode d = json(getAs(owner, "/api/groups/" + g));
        List<String> names = new ArrayList<>();
        d.get("recommendations").forEach(r -> names.add(r.get("name").asText() + ":" + r.get("rooms").asInt()));
        assertThat(names).containsExactly("마라샹궈:2", "텐동:2"); // 빈도 내림차순, 이름순

        // 6번째 방이 생기면 가장 오래된 방은 최근 5개에서 빠진다
        finishRoom(owner, g, "부리토");
        names.clear();
        json(getAs(owner, "/api/groups/" + g)).get("recommendations").forEach(r -> names.add(r.get("name").asText()));
        assertThat(names).containsExactly("부리토"); // 마라샹궈·텐동은 이제 1개 방에만

        String key = json(getAs(owner, "/api/groups/" + g)).get("recommendations").get(0).get("key").asText();
        JsonNode after = json(post(owner, "/api/groups/" + g + "/recommendations", "{\"key\":\"" + key + "\",\"position\":3}")
                .andExpect(status().isOk()));
        assertThat(after.get("menus").get(2).get("name").asText()).isEqualTo("부리토");
        assertThat(after.get("menus").size()).isEqualTo(20);
        assertThat(after.get("recommendations").size()).isZero();
    }
}
