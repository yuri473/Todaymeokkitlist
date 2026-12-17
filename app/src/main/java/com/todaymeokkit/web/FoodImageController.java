package com.todaymeokkit.web;

import com.todaymeokkit.catalog.FoodImages;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * 화면이 메뉴 이름으로 요청하는 음식 사진 (room.js·history.js의 /images/menus/{이름}.webp).
 * 카탈로그 표준 이름과 정확히 같은 메뉴에 확인된 사진이 있을 때만 준다. 그 밖에는 404라 화면은 음식 그림(FoodArt)을 그대로 둔다.
 */
@RestController
public class FoodImageController {
    static final MediaType WEBP = MediaType.parseMediaType("image/webp");
    private final FoodImages images;

    public FoodImageController(FoodImages images) {
        this.images = images;
    }

    @GetMapping("/images/menus/{name}.webp")
    public ResponseEntity<byte[]> byName(@PathVariable("name") String name) {
        return images.keyForName(name).flatMap(images::bytes)
                .map(b -> ResponseEntity.ok().contentType(WEBP)
                        .cacheControl(CacheControl.maxAge(Duration.ofDays(1)).cachePublic())
                        .body(b))
                .orElseGet(() -> ResponseEntity.notFound().cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePublic()).build());
    }
}
