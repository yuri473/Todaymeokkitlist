package com.todaymeokkit.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * B3 QA: 게스트·회원이 남의 방·기록·모임을 건드릴 수 없는지 (권한 경계 매트릭스).
 * 막힘은 401/403/404/409만 허용한다. 2xx(뚫림)·400(검증이 권한보다 먼저)·5xx는 실패로 본다.
 */
@RequiresMySql
class AccessBoundaryQaTest extends MySqlIntegrationTest {
    private static final Set<Integer> BLOCKED = Set.of(401, 403, 404, 409);
    private final Map<String, Integer> seen = new LinkedHashMap<>();

    private MockHttpServletRequestBuilder as(Browser b, MockHttpServletRequestBuilder req) {
        req.with(csrf());
        if (b.cookies().length > 0) req.cookie(b.cookies());
        if (b.session != null) req.session(b.session);
        return req;
    }

    private void blocked(String label, Browser b, MockHttpServletRequestBuilder req) throws Exception {
        int s = mvc.perform(as(b, req)).andReturn().getResponse().getStatus();
        seen.put(label, s);
    }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder req, String body) {
        return req.contentType("application/json").content(body);
    }

    private MockHttpServletRequestBuilder csv(String url) {
        return MockMvcRequestBuilders.multipart(url).file(new MockMultipartFile("file", "m.csv", "text/csv",
                "name,category\n김밥,KOREAN\n".getBytes(StandardCharsets.UTF_8)));
    }

    private void assertAllBlocked() {
        seen.forEach((k, v) -> System.out.println("[boundary] " + v + "  " + k));
        assertThat(seen).allSatisfy((k, v) -> assertThat(BLOCKED).as(k + " -> " + v).contains(v));
    }

    @Test
    void strangersAndNonHostsCannotDriveSomeoneElsesRoom() throws Exception {
        Browser host = new Browser(), member = new Browser(), stranger = new Browser();
        String code = createRoom(host, "방장");
        join(member, code, "참가자").andExpect(status().isCreated());
        createRoom(stranger, "남남"); // 다른 방의 유효한 게스트 쿠키
        JsonNode before = json(getAs(host, "/api/rooms/" + code));
        String menuId = before.get("menus").get(0).get("id").asText();
        String r = "/api/rooms/" + code;

        for (var e : Map.of("stranger", stranger, "nonHost", member).entrySet()) {
            String who = e.getKey() + " ";
            Browser b = e.getValue();
            if (b == stranger) {
                blocked(who + "GET room", b, MockMvcRequestBuilders.get(r));
                blocked(who + "GET catalog", b, MockMvcRequestBuilders.get(r + "/catalog"));
                blocked(who + "GET result", b, MockMvcRequestBuilders.get(r + "/result"));
                blocked(who + "heartbeat", b, MockMvcRequestBuilders.post(r + "/heartbeat"));
                blocked(who + "host-claims", b, MockMvcRequestBuilders.post(r + "/host-claims"));
            }
            blocked(who + "PUT settings", b, json(MockMvcRequestBuilders.put(r + "/settings"), "{\"title\":\"뺏기\"}"));
            blocked(who + "start", b, json(MockMvcRequestBuilders.post(r + "/start"), "{}"));
            blocked(who + "end", b, MockMvcRequestBuilders.post(r + "/end"));
            blocked(who + "CSV import", b, csv(r + "/menu-imports"));
            blocked(who + "DELETE menu", b, MockMvcRequestBuilders.delete(r + "/menus/" + menuId));
            blocked(who + "result.csv", b, MockMvcRequestBuilders.get(r + "/result.csv"));
        }
        assertAllBlocked();

        JsonNode after = json(getAs(host, "/api/rooms/" + code));
        assertThat(after.get("state").asText()).isEqualTo("LOBBY");
        assertThat(after.get("menus").size()).isEqualTo(before.get("menus").size());
        assertThat(after.get("self").get("host").asBoolean()).isTrue();
    }

    @Test
    void membersCannotReachOtherMembersHistory() throws Exception {
        Browser a = new Browser(), b = new Browser();
        signupAndLogin(a, "owner_a", "에이");
        signupAndLogin(b, "other_b", "비비");
        String code = createRoom(a, "에이");

        blocked("other result.csv", b, MockMvcRequestBuilders.get("/api/me/rooms/" + code + "/result.csv"));
        blocked("other hide", b, MockMvcRequestBuilders.put("/api/me/rooms/" + code + "/hidden"));
        blocked("other unhide", b, MockMvcRequestBuilders.delete("/api/me/rooms/" + code + "/hidden"));
        // 저장 화면은 500이 아니라 방 주소로 보내고, 방 주소는 다시 입장 안내로 보낸다
        MvcResult page = mvc.perform(as(b, MockMvcRequestBuilders.get("/me/rooms/" + code + "/save"))).andReturn();
        assertThat(page.getResponse().getRedirectedUrl()).isEqualTo("/rooms/" + code);
        assertThat(mvc.perform(as(b, MockMvcRequestBuilders.get("/rooms/" + code))).andReturn().getResponse()
                .getRedirectedUrl()).isEqualTo("/join/" + code);
        blocked("other save post", b, MockMvcRequestBuilders.post("/me/rooms/" + code + "/save").param("name", "남의 방"));
        Browser guest = new Browser();
        blocked("guest /api/me/rooms", guest, MockMvcRequestBuilders.get("/api/me/rooms"));
        blocked("guest result.csv", guest, MockMvcRequestBuilders.get("/api/me/rooms/" + code + "/result.csv"));
        assertAllBlocked();

        JsonNode mine = json(getAs(b, "/api/me/rooms"));
        assertThat(mine.toString()).doesNotContain(code);
    }

    @Test
    void nonMembersAndPlainMembersCannotEditAList() throws Exception {
        Browser owner = new Browser(), friend = new Browser(), outsider = new Browser();
        signupAndLogin(owner, "lowner", "주인");
        signupAndLogin(friend, "lfriend", "친구");
        signupAndLogin(outsider, "loutside", "남남");
        MvcResult created = post(owner, "/api/groups", "{\"name\":\"점심팀\"}").andExpect(status().isCreated()).andReturn();
        String g = json(created).get("id").asText();
        String token = json(post(owner, "/api/groups/" + g + "/invites", null).andReturn()).get("token").asText();
        post(friend, "/api/group-invites/accept", "{\"token\":\"" + token + "\"}").andExpect(status().isCreated());
        JsonNode detail = json(getAs(owner, "/api/groups/" + g));
        String ownerId = null;
        for (JsonNode m : detail.get("members")) if (m.get("owner").asBoolean()) ownerId = m.get("userId").asText();
        StringBuilder menus = new StringBuilder("{\"menuIds\":[");
        for (JsonNode m : detail.get("menus")) menus.append('"').append(m.get("menuId").asText()).append("\",");
        menus.setLength(menus.length() - 1);
        menus.append("]}");
        String base = "/api/groups/" + g;

        blocked("outsider GET", outsider, MockMvcRequestBuilders.get(base));
        blocked("outsider page", outsider, MockMvcRequestBuilders.get("/groups/" + g));
        for (var e : Map.of("outsider", outsider, "member", friend).entrySet()) {
            String who = e.getKey() + " ";
            blocked(who + "PUT menus", e.getValue(), json(MockMvcRequestBuilders.put(base + "/menus"), menus.toString()));
            blocked(who + "CSV import", e.getValue(), csv(base + "/menu-imports"));
            blocked(who + "recommendation", e.getValue(), json(MockMvcRequestBuilders.post(base + "/recommendations"),
                    "{\"key\":\"x\",\"position\":1}"));
            blocked(who + "rotate invite", e.getValue(), MockMvcRequestBuilders.post(base + "/invites"));
            blocked(who + "remove owner", e.getValue(), MockMvcRequestBuilders.delete(base + "/members/" + ownerId));
        }
        blocked("guest GET", new Browser(), MockMvcRequestBuilders.get(base));
        assertAllBlocked();

        // 초대 링크는 그대로 유효하고 소유자·멤버 수도 그대로
        JsonNode after = json(getAs(owner, "/api/groups/" + g));
        assertThat(after.get("members").size()).isEqualTo(2);
        assertThat(after.get("menus").toString()).isEqualTo(detail.get("menus").toString());
    }

    @Test
    void loginNeverRedirectsOffSite() throws Exception {
        Browser b = new Browser();
        signupAndLogin(b, "safe_u", "안전");
        for (String evil : new String[] {"//evil.example/x", "https://evil.example/", "/\\evil.example"}) {
            Browser again = new Browser();
            MvcResult r = mvc.perform(MockMvcRequestBuilders.post("/login").with(csrf())
                    .param("username", "safe_u").param("password", "password-123")
                    .param("continue", evil).param("redirect", evil).param("returnTo", evil)
                    .header("Referer", evil)).andReturn();
            assertThat(r.getResponse().getRedirectedUrl()).as(evil).isEqualTo("/me/rooms");
        }
    }
}
