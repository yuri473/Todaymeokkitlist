package com.todaymeokkit.builder;

import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;

/**
 * 공공데이터포털 원본 파일 다운로드 (포털 '파일데이터' 팝업의 CSV 다운로드와 같은 요청).
 * 데이터셋 페이지: https://www.data.go.kr/data/15100064/standard.do
 * 파일: 식품의약품안전처_통합식품영양성분정보 (atchFileId는 연 1회 갱신 때 바뀔 수 있음)
 */
final class Fetcher {
    static final String PORTAL = "https://www.data.go.kr";
    static final String DEFAULT_FILE_ID = "FILE_000000007775100";

    static void fetch(Path out, String atchFileId) throws IOException, InterruptedException {
        HttpClient http = HttpClient.newBuilder().proxy(ProxySelector.getDefault())
                .connectTimeout(Duration.ofSeconds(30)).followRedirects(HttpClient.Redirect.NORMAL).build();
        String form = "atchFileId=" + URLEncoder.encode(atchFileId, StandardCharsets.UTF_8) + "&fileDetailSn=1";
        HttpRequest check = HttpRequest.newBuilder(URI.create(PORTAL + "/cmm/cmm/check-limit.json"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Referer", PORTAL + "/data/15100064/standard.do")
                .header("X-Requested-With", "XMLHttpRequest")
                .POST(HttpRequest.BodyPublishers.ofString(form)).timeout(Duration.ofSeconds(60)).build();
        String body = send(http, check, HttpResponse.BodyHandlers.ofString()).body();
        if (body.contains("\"needCaptcha\":true")) {
            throw new IOException("포털이 보안문자를 요구합니다. 브라우저로 내려받아 adapt 명령에 넘겨 주세요.");
        }
        Files.createDirectories(out.toAbsolutePath().getParent());
        Path tmp = out.resolveSibling(out.getFileName() + ".part");
        HttpRequest get = HttpRequest.newBuilder(URI.create(PORTAL + "/cmm/cmm/fileDownload.do?atchFileId="
                        + URLEncoder.encode(atchFileId, StandardCharsets.UTF_8) + "&fileDetailSn=1"))
                .header("Referer", PORTAL + "/data/15100064/standard.do").timeout(Duration.ofMinutes(10)).GET().build();
        HttpResponse<Path> res = send(http, get, HttpResponse.BodyHandlers.ofFile(tmp));
        if (res.statusCode() != 200 || Files.size(tmp) < 1_000_000) {
            throw new IOException("다운로드 실패: HTTP " + res.statusCode() + ", " + Files.size(tmp) + " bytes");
        }
        Files.move(tmp, out, StandardCopyOption.REPLACE_EXISTING);
        System.out.println("downloaded " + Files.size(out) + " bytes → " + out + " sha256=" + MfdsAdapter.sha256(out));
    }

    /** 포털 연결이 가끔 끊겨 최대 5번 다시 시도한다. */
    private static <T> HttpResponse<T> send(HttpClient http, HttpRequest req, HttpResponse.BodyHandler<T> h)
            throws IOException, InterruptedException {
        IOException last = null;
        for (int i = 0; i < 5; i++) {
            try {
                return http.send(req, h);
            } catch (IOException e) {
                last = e;
                Thread.sleep(3000L * (i + 1));
            }
        }
        throw last;
    }
}
