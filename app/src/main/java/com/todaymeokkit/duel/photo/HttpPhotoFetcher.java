package com.todaymeokkit.duel.photo;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/** 사진 바이트 받기: 리다이렉트를 따르지 않고, 이미지 형식·크기(256KB)를 확인한다. 주소 검사는 DuelPhotos가 먼저 한다. */
@Component
public class HttpPhotoFetcher implements PhotoFetcher {
    static final int MAX_BYTES = 256 * 1024;
    private static final Set<String> TYPES = Set.of("image/jpeg", "image/png", "image/webp", "image/gif");
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
            .followRedirects(HttpClient.Redirect.NEVER).build();

    @Override
    public Optional<Image> fetch(URI uri) {
        try {
            HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(3)).GET().build();
            HttpResponse<InputStream> res = http.send(req, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = res.body()) {
                String type = res.headers().firstValue("Content-Type").orElse("").split(";")[0].trim().toLowerCase();
                if (res.statusCode() != 200 || !TYPES.contains(type)) return Optional.empty();
                byte[] bytes = in.readNBytes(MAX_BYTES + 1);
                if (bytes.length == 0 || bytes.length > MAX_BYTES) return Optional.empty();
                return Optional.of(new Image(type, bytes));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
