package com.todaymeokkit.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** 음식 사진 파일과 작업 목록(image_worklist.tsv)이 서로 맞는지 확인한다. DB 없이 돈다. */
class FoodImageFilesTest {
    static final Path FOODS = Path.of("src", "main", "resources", "static", "images", "foods");
    static final Path WORKLIST = Path.of("..", "data", "catalog", "curation", "image_worklist.tsv");

    record Row(String key, String name, String status, String sourceUrl, String license, String attribution) {}

    static List<Row> worklist() throws IOException {
        List<String> lines = Files.readAllLines(WORKLIST, StandardCharsets.UTF_8);
        assertThat(lines.get(0)).isEqualTo("menu_key\tname_ko\tfamily_id\tdisplay_category\tpriority\tproposed_path\tstatus\tsource_url\tlicense\tattribution");
        return lines.stream().skip(1).map(l -> l.split("\t", -1))
                .map(c -> new Row(c[0], c[1], c[6], c[7], c[8], c[9])).toList();
    }

    static Set<String> files() throws IOException {
        try (Stream<Path> s = Files.list(FOODS)) {
            return s.map(p -> p.getFileName().toString()).collect(Collectors.toSet());
        }
    }

    @Test
    void everyApprovedMenuHasOneFileWithCreditsAndNothingElse() throws IOException {
        List<Row> rows = worklist();
        assertThat(rows).hasSize(223);
        Set<String> files = files();
        Set<String> withPhoto = rows.stream().filter(r -> !r.status().equals("UNSECURED")).map(r -> r.key() + ".webp").collect(Collectors.toSet());
        assertThat(files).isEqualTo(withPhoto); // 목록에 기록된 사진만, 메뉴마다 하나씩
        for (Row r : rows) {
            assertThat(r.status()).as(r.key()).isIn("APPROVED", "USER_PROVIDED", "UNSECURED");
            if (r.status().equals("APPROVED")) {
                assertThat(r.sourceUrl()).as(r.key()).startsWith("https://");
                assertThat(r.license()).as(r.key()).isIn("CC BY 2.0", "CC BY-SA 2.0", "CC0 1.0"); // NC·ND 금지
                assertThat(r.attribution()).as(r.key()).isNotBlank();
            } else if (r.status().equals("USER_PROVIDED")) { // 팀원이 직접 모은 사진: 출처 확인 전까지 표시를 남긴다
                assertThat(r.attribution()).as(r.key()).startsWith("사용자 제공 사진");
            } else {
                assertThat(r.sourceUrl() + r.license() + r.attribution()).as(r.key()).isEmpty();
            }
        }
    }

    @Test
    void filesAreSquareWebpAndNoTwoMenusShareAPhoto() throws Exception {
        Map<String, String> seen = new HashMap<>();
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        for (String f : files()) {
            byte[] b = Files.readAllBytes(FOODS.resolve(f));
            assertThat(new String(b, 0, 4, StandardCharsets.US_ASCII)).as(f).isEqualTo("RIFF");
            assertThat(new String(b, 8, 4, StandardCharsets.US_ASCII)).as(f).isEqualTo("WEBP");
            assertThat(b.length).as(f).isLessThan(120_000);
            String prev = seen.put(HexFormat.of().formatHex(sha.digest(b)), f);
            assertThat(prev).as("같은 사진: " + f).isNull();
            int[] wh = webpSize(b);
            assertThat(wh).as(f).containsExactly(512, 512);
        }
    }

    /** VP8 / VP8L / VP8X 헤더에서 가로·세로를 읽는다. */
    static int[] webpSize(byte[] b) {
        String chunk = new String(b, 12, 4, StandardCharsets.US_ASCII);
        switch (chunk) {
            case "VP8 " -> {
                return new int[] {(u8(b, 26) | u8(b, 27) << 8) & 0x3fff, (u8(b, 28) | u8(b, 29) << 8) & 0x3fff};
            }
            case "VP8L" -> {
                int bits = u8(b, 21) | u8(b, 22) << 8 | u8(b, 23) << 16 | u8(b, 24) << 24;
                return new int[] {(bits & 0x3fff) + 1, ((bits >> 14) & 0x3fff) + 1};
            }
            default -> {
                return new int[] {1 + (u8(b, 24) | u8(b, 25) << 8 | u8(b, 26) << 16), 1 + (u8(b, 27) | u8(b, 28) << 8 | u8(b, 29) << 16)};
            }
        }
    }

    static int u8(byte[] b, int i) {
        return b[i] & 0xff;
    }

}
