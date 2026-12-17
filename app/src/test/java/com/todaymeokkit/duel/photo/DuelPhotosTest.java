package com.todaymeokkit.duel.photo;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.todaymeokkit.support.MutableClock;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** 사진 검색: 허용 호스트 https만, 화면에는 번호만, 만료·실패는 '사진 없음'. */
class DuelPhotosTest {
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-13T03:00:00Z"));
    private final List<URI> fetched = new ArrayList<>();
    private final PhotoFetcher fetcher = uri -> {
        fetched.add(uri);
        return Optional.of(new PhotoFetcher.Image("image/jpeg", new byte[]{1, 2, 3}));
    };

    private DuelPhotos photos(PhotoSearch search) {
        return new DuelPhotos(Optional.ofNullable(search), fetcher, clock, "search.pstatic.net", Optional.empty());
    }

    private static PhotoSearch.Found found(String thumb) {
        return new PhotoSearch.Found(thumb, "https://www.blog.example/post/1");
    }

    @Test
    void onlyHttpsAllowedHostsAreKeptAndAtMostThree() {
        DuelPhotos p = photos(q -> List.of(
                found("http://search.pstatic.net/a.jpg"),            // http
                found("https://evil.example/a.jpg"),                 // 다른 호스트
                found("https://user@search.pstatic.net/a.jpg"),      // 사용자 정보
                found("https://search.pstatic.net:8443/a.jpg"),      // 다른 포트
                found("https://search.pstatic.net.evil.example/a"),  // 비슷한 호스트
                found("https://search.pstatic.net/common/?src=1"),
                found("https://SEARCH.pstatic.net/common/?src=2"),
                found("https://search.pstatic.net/common/?src=3"),
                found("https://search.pstatic.net/common/?src=4")));
        List<DuelPhotos.Photo> result = p.search("떡볶이");
        assertThat(result).hasSize(DuelPhotos.MAX_RESULTS).allSatisfy(ph -> {
            assertThat(ph.id()).matches("[A-Za-z0-9_-]{22}");
            assertThat(ph.source()).isEqualTo("blog.example");
        });
        assertThat(p.image(result.get(0).id())).isPresent();
        assertThat(fetched).containsExactly(URI.create("https://search.pstatic.net/common/?src=1"));
    }

    @Test
    void unknownOrExpiredIdsGiveNothingAndKeepExtends() {
        DuelPhotos p = photos(q -> List.of(found("https://search.pstatic.net/x"), found("https://search.pstatic.net/y")));
        List<DuelPhotos.Photo> r = p.search("피자");
        assertThat(p.image("nope")).isEmpty();
        assertThat(p.find(null)).isEmpty();
        clock.advance(Duration.ofHours(2));
        p.keep(List.of(r.get(0).id()));
        clock.advance(Duration.ofHours(2));
        p.sweep();
        assertThat(p.find(r.get(0).id())).isPresent();
        assertThat(p.find(r.get(1).id())).isEmpty();
        assertThat(p.image(r.get(1).id())).isEmpty();
        assertThat(p.size()).isEqualTo(1);
    }

    @Test
    void withoutProviderSearchIsDisabledAndEmpty() {
        DuelPhotos p = photos(null);
        assertThat(p.enabled()).isFalse();
        assertThat(p.search("치킨")).isEmpty();
    }

    @Test
    void naverResponseKeepsThumbnailAndLinkOnly() throws Exception {
        var root = new ObjectMapper().readTree("""
                {"total":2,"items":[
                  {"title":"<b>떡볶이</b>","link":"https://blog.example/1","thumbnail":"https://search.pstatic.net/a","sizeheight":"300","sizewidth":"400"},
                  {"title":"빈 썸네일","link":"https://blog.example/2","thumbnail":""}]}""");
        assertThat(NaverPhotoSearch.parse(root)).containsExactly(
                new PhotoSearch.Found("https://search.pstatic.net/a", "https://blog.example/1"));
        assertThat(NaverPhotoSearch.parse(new ObjectMapper().readTree("{}"))).isEmpty();
    }
}
