package com.todaymeokkit.builder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * 테스트용 합성 데이터(실제 공개 데이터가 아님). 실제 처리 결과는 data/output/의 리포트를 본다.
 */
final class Fixtures {
    private Fixtures() {}

    static Path rules(Path dir) throws IOException {
        Files.createDirectories(dir);
        write(dir.resolve("aliases.csv"), "alias,canonical\n돈까스,돈가스\n닭튀김,치킨\n어묵국(어묵탕),어묵탕\n");
        write(dir.resolve("exclude_rules.csv"), "match,pattern,reason\nexact,커피,BEVERAGE\ncontains,케이크,DESSERT_BAKERY\nsuffix,나물,SIDE_DISH\nexact,쌀밥,SINGLE_INGREDIENT\ncontains,소스,CONDIMENT\n");
        write(dir.resolve("category_rules.csv"), "priority,match,pattern,category\n"
                + "1,contains,돈가스,JAPANESE\n1,contains,짜장,CHINESE\n1,contains,피자,WESTERN\n1,exact,치킨,OTHER\n1,contains,샌드위치,WESTERN\n1,contains,샐러드,OTHER\n"
                + "2,suffix,찌개,KOREAN\n2,suffix,탕,KOREAN\n2,suffix,밥,KOREAN\n");
        write(dir.resolve("category_overrides.csv"), "canonical_key,category\n카레라이스,OTHER\n");
        return dir;
    }

    static void write(Path p, String s) throws IOException {
        Files.writeString(p, s, StandardCharsets.UTF_8);
    }

    static List<Pipeline.Input> inputs(String... idAndName) {
        List<Pipeline.Input> out = new ArrayList<>();
        for (int i = 0; i < idAndName.length; i += 2) out.add(new Pipeline.Input(idAndName[i], idAndName[i + 1], "음식", i / 2 + 2));
        return out;
    }
}
