package com.todaymeokkit.duel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todaymeokkit.duel.photo.PhotoFetcher;
import com.todaymeokkit.duel.photo.PhotoSearch;
import com.todaymeokkit.support.MySqlIntegrationTest;
import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 사진 검색 흐름. 외부 API 대신 테스트 전용 공급자를 쓴다(가짜 구현은 테스트에만). */
@Import(DuelPhotoApiTest.StubPhotos.class)
class DuelPhotoApiTest extends MySqlIntegrationTest {
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G'};

    @TestConfiguration
    static class StubPhotos {
        @Bean
        @Primary
        PhotoSearch stubSearch() {
            return q -> q.contains("없음") ? List.of() : List.of(
                    new PhotoSearch.Found("https://search.pstatic.net/a?q=" + q, "https://blog.example/1"),
                    new PhotoSearch.Found("https://evil.example/b", "https://blog.example/2"));
        }

        @Bean
        @Primary
        PhotoFetcher stubFetcher() {
            return uri -> Optional.of(new PhotoFetcher.Image("image/png", PNG));
        }
    }

    @Autowired DuelStore store;
    private Cookie host;
    private String code;

    @BeforeEach
    void room() throws Exception {
        store.clear();
        MvcResult r = mvc.perform(MockMvcRequestBuilders.post("/api/duels").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"nickname\":\"민지\"}")).andReturn();
        code = json(r).get("code").asText();
        String h = r.getResponse().getHeader("Set-Cookie");
        host = new Cookie(DuelService.COOKIE, h.substring(DuelService.COOKIE.length() + 1, h.indexOf(';')));
    }

    @Test
    void searchPickAndServePhoto() throws Exception {
        String id = json(mvc.perform(get("/api/duels/" + code + "/photos").param("q", "떡볶이").cookie(host))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.photos.length()").value(1))       // 허용 호스트만
                .andExpect(jsonPath("$.photos[0].source").value("blog.example"))
                .andExpect(jsonPath("$.photos[0].thumbnail").doesNotExist())) // 원본 주소는 내보내지 않음
                .get("photos").get(0).get("id").asText();

        mvc.perform(MockMvcRequestBuilders.post("/api/duels/" + code + "/cheer").with(csrf()).cookie(host)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"떡볶이\",\"photoId\":\"" + id + "\"}"))
                .andExpect(jsonPath("$.candidates[0].photo").value(id));
        mvc.perform(get("/api/duels/photos/" + id)).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Cache-Control", "max-age=3600, private"))
                .andExpect(content().bytes(PNG));
        mvc.perform(get("/api/duels/photos/" + "A".repeat(22))).andExpect(status().isNotFound());
        mvc.perform(get("/api/duels/photos/..%2F..%2Fetc")).andExpect(status().is4xxClientError()); // 방화벽 또는 형식 검사에서 거절
    }

    @Test
    void unknownPhotoIdStillAddsWithoutPhotoAndSearchNeedsSeat() throws Exception {
        mvc.perform(MockMvcRequestBuilders.post("/api/duels/" + code + "/cheer").with(csrf()).cookie(host)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"피자\",\"photoId\":\"https://evil.example/x\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.candidates[0].photo").doesNotExist());
        mvc.perform(get("/api/duels/" + code + "/photos").param("q", "피자")).andExpect(status().isForbidden());
        mvc.perform(get("/api/duels/" + code + "/photos").param("q", " ").cookie(host)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/duels/" + code + "/photos").param("q", "결과없음").cookie(host))
                .andExpect(jsonPath("$.enabled").value(true)).andExpect(jsonPath("$.photos.length()").value(0));
        for (int i = 0; i < DuelRoom.PHOTO_SEARCH_PER_MINUTE - 1; i++) {
            mvc.perform(get("/api/duels/" + code + "/photos").param("q", "피자" + i).cookie(host)).andExpect(status().isOk());
        }
        mvc.perform(get("/api/duels/" + code + "/photos").param("q", "피자").cookie(host)).andExpect(status().isTooManyRequests());
        assertThat(store.photoIds()).isEmpty();
    }
}
