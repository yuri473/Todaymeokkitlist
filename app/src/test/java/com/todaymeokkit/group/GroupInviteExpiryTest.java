package com.todaymeokkit.group;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.todaymeokkit.support.MySqlIntegrationTest;
import com.todaymeokkit.support.RequiresMySql;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 모임 초대 링크 24시간 만료 (UX V4 §6, 승인된 정책 변경). 서버가 만료를 직접 검사하는지 본다. */
@RequiresMySql
class GroupInviteExpiryTest extends MySqlIntegrationTest {

    private String createGroup(Browser owner) throws Exception {
        return json(post(owner, "/api/groups", "{\"name\":\"컴공과\"}").andExpect(status().isCreated())).get("id").asText();
    }

    private JsonNode invite(Browser owner, String groupId) throws Exception {
        return json(post(owner, "/api/groups/" + groupId + "/invites", null).andExpect(status().isCreated()));
    }

    private String accept(String token) {
        return "{\"token\":\"" + token + "\"}";
    }

    @Test
    void linkWorksFor24HoursThenExpiresButMembersStay() throws Exception {
        Browser owner = new Browser(), early = new Browser(), late = new Browser();
        signupAndLogin(owner, "owner1", "민지");
        signupAndLogin(early, "early1", "준호");
        signupAndLogin(late, "late01", "수아");
        String g = createGroup(owner);

        JsonNode inv = invite(owner, g);
        String token = inv.get("token").asText();
        assertThat(Instant.parse(inv.get("expiresAt").asText())).isEqualTo(T0.plus(Duration.ofHours(24)));

        clock.advance(Duration.ofHours(23).plusMinutes(59)); // 아직 유효
        post(early, "/api/group-invites/accept", accept(token)).andExpect(status().isCreated());

        clock.advance(Duration.ofMinutes(1)); // 정확히 24시간: 만료
        post(late, "/api/group-invites/accept", accept(token))
                .andExpect(status().isGone()).andExpect(jsonPath("$.error.code").value("INVITE_EXPIRED"));
        getAs(late, "/group-invites/" + token)
                .andExpect(status().isGone()).andExpect(view().name("rooms/notice"))
                .andExpect(model().attribute("noticeKey", "group.inviteExpired"));
        mvc.perform(MockMvcRequestBuilders.post("/group-invites/" + token).with(csrf()).session(late.session))
                .andExpect(status().isGone());

        // 이미 가입한 멤버는 만료와 상관없이 그대로이고, 옛 링크를 열어도 모임으로 간다
        post(early, "/api/group-invites/accept", accept(token)).andExpect(status().isOk());
        getAs(early, "/group-invites/" + token).andExpect(redirectedUrl("/groups/" + g));
        assertThat(json(getAs(owner, "/api/groups/" + g)).get("members").size()).isEqualTo(2);
    }

    @Test
    void reissueAfterExpiryGivesFreshLinkAndOldOneStaysInvalid() throws Exception {
        Browser owner = new Browser(), friend = new Browser();
        signupAndLogin(owner, "owner2", "민지");
        signupAndLogin(friend, "friend2", "준호");
        String g = createGroup(owner);
        String old = invite(owner, g).get("token").asText();

        clock.advance(Duration.ofHours(25));
        JsonNode fresh = invite(owner, g);
        assertThat(Instant.parse(fresh.get("expiresAt").asText())).isEqualTo(clock.instant().plus(Duration.ofHours(24)));

        // 재발급하면 이전 링크는 '바뀐 링크'(404)로, 새 링크는 가입 가능
        post(friend, "/api/group-invites/accept", accept(old)).andExpect(status().isNotFound());
        post(friend, "/api/group-invites/accept", accept(fresh.get("token").asText())).andExpect(status().isCreated());
        // 발급은 여전히 모임장만
        post(friend, "/api/groups/" + g + "/invites", null).andExpect(status().isForbidden());
    }

    @Test
    void linkWithoutExpiryFromBeforeThePolicyCannotBeUsed() throws Exception {
        Browser owner = new Browser(), friend = new Browser();
        signupAndLogin(owner, "owner3", "민지");
        signupAndLogin(friend, "friend3", "준호");
        String g = createGroup(owner);
        String token = invite(owner, g).get("token").asText();
        jdbc.update("UPDATE menu_group SET invite_expires_at = NULL WHERE id = ?", Long.valueOf(g)); // 정책 전 링크

        post(friend, "/api/group-invites/accept", accept(token)).andExpect(status().isGone());
    }
}
