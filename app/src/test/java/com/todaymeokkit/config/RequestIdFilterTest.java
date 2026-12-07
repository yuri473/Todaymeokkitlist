package com.todaymeokkit.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RequestIdFilterTest {
    @Test
    void invitationTokensAreMaskedInAccessLog() {
        assertThat(RequestIdFilter.maskPath("/group-invites/AbC-123_xyz")).isEqualTo("/group-invites/***");
        assertThat(RequestIdFilter.maskPath("/rooms/01ABCDEFGHJKMNPQ")).isEqualTo("/rooms/01ABCDEFGHJKMNPQ");
        assertThat(RequestIdFilter.maskPath(null)).isEmpty();
    }
}
