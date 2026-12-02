package com.todaymeokkit.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class RoomCodeTest {
    @Test
    void generatesSixteenCrockfordChars() {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            String code = RoomCode.generate();
            assertThat(RoomCode.isValid(code)).as(code).isTrue();
            seen.add(code);
        }
        assertThat(seen).hasSize(1000);
    }

    @Test
    void parsesLinksAndLooseInput() {
        assertThat(RoomCode.parse("http://localhost:8080/join/01ABCDEFGHJKMNPQ")).contains("01ABCDEFGHJKMNPQ");
        assertThat(RoomCode.parse("https://x.y/rooms/01ABCDEFGHJKMNPQ/?a=1")).contains("01ABCDEFGHJKMNPQ");
        assertThat(RoomCode.parse(" 01ab-cdef-ghjk-mnpq ")).contains("01ABCDEFGHJKMNPQ");
        assertThat(RoomCode.parse("o1abcdefghjkmnpq")).contains("01ABCDEFGHJKMNPQ"); // O→0
        assertThat(RoomCode.parse("short")).isEmpty();
        assertThat(RoomCode.parse(null)).isEmpty();
    }
}
