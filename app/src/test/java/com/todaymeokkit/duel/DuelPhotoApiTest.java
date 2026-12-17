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
        String id = json(mvc.perform(get("/api/duels/" + code + "/photos").param("q", "허니콤보").cookie(host))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.menu").doesNotExist())            // 카탈로그에 없는 브랜드 메뉴 → 외부 검색
                .andExpect(jsonPath("$.photos.length()").value(1))       // 허용 호스트만
                .andExpect(jsonPath("$.photos[0].source").value("blog.example"))
                .andExpect(jsonPath("$.photos[0].thumbnail").doesNotExist())) // 원본 주소는 내보내지 않음
                .get("photos").get(0).get("id").asText();

        mvc.perform(MockMvcRequestBuilders.post("/api/duels/" + code + "/cheer").with(csrf()).cookie(host)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"허니콤보\",\"photoId\":\"" + id + "\"}"))
                .andExpect(jsonPath("$.candidates[0].name").value("허니콤보"))
                .andExpect(jsonPath("$.candidates[0].photo").value(id));
        mvc.perform(get("/api/duels/photos/" + id)).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Cache-Control", "max-age=3600, private"))
                .andExpect(content().bytes(PNG));
        mvc.perform(get("/api/duels/photos/" + "A".repeat(22))).andExpect(status().isNotFound());
        mvc.perform(get("/api/duels/photos/..%2F..%2Fetc")).andExpect(status().is4xxClientError()); // 방화벽 또는 형식 검사에서 거절
    }

    @Test
    void catalogPhotoComesFirstForNameAndAlias() throws Exception {
        // 별칭(돈까스)도 표준 이름(돈가스)으로 찾고, 카탈로그 사진이 있으면 외부 검색 없이 그 사진만 준다.
        mvc.perform(get("/api/duels/" + code + "/photos").param("q", "돈까스").cookie(host))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.menu").value("돈가스"))
                .andExpect(jsonPath("$.photos.length()").value(1))
                .andExpect(jsonPath("$.photos[0].id").value("food.tonkatsu-01"))
                .andExpect(jsonPath("$.photos[0].source").value(""));
        // 사진을 고르지 않고 추가해도 표준 이름과 카탈로그 사진이 붙는다.
        mvc.perform(MockMvcRequestBuilders.post("/api/duels/" + code + "/cheer").with(csrf()).cookie(host)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"돈까스\"}"))
                .andExpect(jsonPath("$.candidates[0].name").value("돈가스"))
                .andExpect(jsonPath("$.candidates[0].photo").value("food.tonkatsu-01"));
        mvc.perform(get("/api/duels/photos/food.tonkatsu-01")).andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/webp"))
                .andExpect(header().string("Cache-Control", "max-age=86400, public"));
        mvc.perform(get("/api/duels/photos/food.no-such-01")).andExpect(status().isNotFound());

        // 카탈로그 메뉴지만 사진이 미확보(즉석떡볶이)면 외부 검색 결과를 준다.
        mvc.perform(get("/api/duels/" + code + "/photos").param("q", "즉석떡볶이").cookie(host))
                .andExpect(jsonPath("$.menu").value("즉석떡볶이"))
                .andExpect(jsonPath("$.photos.length()").value(1))
                .andExpect(jsonPath("$.photos[0].source").value("blog.example"));
        assertThat(store.photoIds()).hasSize(1); // 외부 검색 결과는 메모리에만 잠깐 둔다
    }

    @Test
    void photoChoiceIsRespected() throws Exception {
        // '사진 없이'("")를 고르면 카탈로그 사진도 붙이지 않는다.
        mvc.perform(MockMvcRequestBuilders.post("/api/duels/" + code + "/cheer").with(csrf()).cookie(host)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"토마토파스타\",\"photoId\":\"\"}"))
                .andExpect(jsonPath("$.candidates[0].name").value("토마토파스타"))
                .andExpect(jsonPath("$.candidates[0].photo").doesNotExist());
        // 다른 메뉴의 카탈로그 사진 번호는 받지 않는다(크림파스타에 피자 사진 X).
        mvc.perform(MockMvcRequestBuilders.post("/api/duels/" + code + "/cheer").with(csrf()).cookie(host)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"크림파스타\",\"photoId\":\"food.pizza-01\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidates[0].name").value("크림파스타")) // 응원은 한 사람당 하나라 새 후보만 보인다
                .andExpect(jsonPath("$.candidates[0].photo").doesNotExist());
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
        mvc.perform(get("/api/duels/" + code + "/photos").param("q", "허니콤보").cookie(host)).andExpect(status().isTooManyRequests());
        // 카탈로그 사진은 외부 검색 횟수를 쓰지 않으므로 한도에 걸려도 보여 준다.
        mvc.perform(get("/api/duels/" + code + "/photos").param("q", "피자").cookie(host)).andExpect(status().isOk())
                .andExpect(jsonPath("$.photos[0].id").value("food.pizza-01"));
        assertThat(store.photoIds()).isEmpty();
    }
}
