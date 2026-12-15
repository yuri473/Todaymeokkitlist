package com.todaymeokkit.duel.photo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;

/**
 * 네이버 검색 API(이미지). 키는 서버 환경변수(NAVER_CLIENT_ID, NAVER_CLIENT_SECRET)에만 두고 화면에 내보내지 않는다.
 * 키가 없으면 이 빈은 만들어지지 않고 사진 검색은 '사진 없이'로만 진행된다.
 */
@Component
@ConditionalOnExpression("!'${app.duel.photos.naver.client-id:}'.isBlank()")
public class NaverPhotoSearch implements PhotoSearch {
    static final String ENDPOINT = "https://openapi.naver.com/v1/search/image";
    static final int DISPLAY = 8;
    private static final Logger log = LoggerFactory.getLogger(NaverPhotoSearch.class);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final ObjectMapper mapper;
    private final String clientId;
    private final String clientSecret;

    public NaverPhotoSearch(ObjectMapper mapper,
                            @Value("${app.duel.photos.naver.client-id}") String clientId,
                            @Value("${app.duel.photos.naver.client-secret:}") String clientSecret) {
        this.mapper = mapper;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    @Override
    public List<Found> search(String query) {
        try {
            URI uri = URI.create(ENDPOINT + "?display=" + DISPLAY + "&filter=medium&query="
                    + URLEncoder.encode(query + " 음식", StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(3))
                    .header("X-Naver-Client-Id", clientId).header("X-Naver-Client-Secret", clientSecret).GET().build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) {
                log.warn("naver image search status {}", res.statusCode()); // 응답 본문·키는 기록하지 않는다
                return List.of();
            }
            return parse(mapper.readTree(res.body()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        } catch (Exception e) {
            log.warn("naver image search failed: {}", e.getClass().getSimpleName());
            return List.of();
        }
    }

    /** items[].thumbnail(작은 사진)과 items[].link(출처)만 쓴다. */
    static List<Found> parse(JsonNode root) {
        List<Found> out = new ArrayList<>();
        for (JsonNode item : root.path("items")) {
            String thumb = item.path("thumbnail").asText("");
            String link = item.path("link").asText("");
            if (!thumb.isEmpty()) out.add(new Found(thumb, link));
        }
        return out;
    }
}
