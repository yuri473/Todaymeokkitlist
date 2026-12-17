package com.todaymeokkit.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.todaymeokkit.catalog.FoodImages;
import com.todaymeokkit.support.MySqlIntegrationTest;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 화면이 쓰는 /images/menus/{메뉴 이름}.webp 가 정확히 그 메뉴의 사진을 주는지 확인한다. */
class FoodImageControllerTest extends MySqlIntegrationTest {
    static final Path FOODS = Path.of("src", "main", "resources", "static", "images", "foods");

    @Autowired FoodImages images;

    private byte[] served(String name) throws Exception {
        return mvc.perform(get("/images/menus/" + name + ".webp"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/webp"))
                .andReturn().getResponse().getContentAsByteArray();
    }

    @Test
    void variantsGetTheirOwnPhoto() throws Exception {
        assertThat(served("토마토파스타")).isEqualTo(Files.readAllBytes(FOODS.resolve("pasta-02.webp")));
        assertThat(served("크림파스타")).isEqualTo(Files.readAllBytes(FOODS.resolve("pasta-03.webp")));
        assertThat(served("불고기피자")).isEqualTo(Files.readAllBytes(FOODS.resolve("pizza-06.webp")));
        assertThat(served("고구마피자")).isEqualTo(Files.readAllBytes(FOODS.resolve("pizza-02.webp")));
        assertThat(served("삼겹살")).isEqualTo(Files.readAllBytes(FOODS.resolve("pork-belly-01.webp")));
    }

    @Test
    void unsecuredOrUnknownNamesFallBackToFoodArt() throws Exception {
        // 404면 화면이 img를 지우고 FoodArt를 그대로 보여 준다(다른 음식 사진으로 대신하지 않음).
        for (String name : new String[] {"즉석떡볶이", "쟁반짜장", "허니콤보", "없는메뉴"}) {
            mvc.perform(get("/images/menus/" + name + ".webp")).andExpect(status().isNotFound());
        }
        mvc.perform(get("/images/menus/..%2F..%2Fapplication.webp")).andExpect(status().is4xxClientError());
        assertThat(images.keyForName("즉석떡볶이")).isEmpty();
        assertThat(images.keys()).hasSize(200);
    }
}
