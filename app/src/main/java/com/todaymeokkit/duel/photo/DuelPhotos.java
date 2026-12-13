package com.todaymeokkit.duel.photo;

import java.net.URI;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 메뉴 배틀 사진 검색(선택 기능). 검색 결과 주소는 서버에만 두고 화면에는 무작위 번호만 준다.
 * 사진은 그 번호로만 받아 올 수 있어 임의 주소를 대신 요청하는 통로(SSRF)가 되지 않는다.
 * 허용 호스트의 https 주소만 받고, 사진 바이트는 저장하지 않는다. 검색·사진 실패는 모두 '사진 없음'으로 끝난다.
 */
@Service
public class DuelPhotos {
    public static final int MAX_RESULTS = 3; // B3: 사진 3칸 + '사진 없이'
    static final Duration TTL = Duration.ofHours(3);
    static final int MAX_ENTRIES = 5_000;
    private static final SecureRandom IDS = new SecureRandom();

    /** 화면에 주는 사진 정보: 번호와 출처 사이트 이름. */
    public record Photo(String id, String source) {}

    private record Entry(URI thumbnail, String source, Instant expires) {}

    private final Optional<PhotoSearch> search;
    private final PhotoFetcher fetcher;
    private final Clock clock;
    private final Set<String> hosts;
    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public DuelPhotos(Optional<PhotoSearch> search, PhotoFetcher fetcher, Clock clock,
                      @Value("${app.duel.photos.hosts:search.pstatic.net}") String hosts) {
        this.search = search;
        this.fetcher = fetcher;
        this.clock = clock;
        this.hosts = Set.of(hosts.toLowerCase(Locale.ROOT).split("\\s*,\\s*"));
    }

    public boolean enabled() { return search.isPresent(); }

    public List<Photo> search(String query) {
        if (search.isEmpty()) return List.of();
        List<Photo> out = new ArrayList<>();
        for (PhotoSearch.Found f : search.get().search(query)) {
            URI thumb = allowed(f.thumbnail());
            if (thumb == null) continue;
            out.add(register(thumb, sourceOf(f.link())));
            if (out.size() == MAX_RESULTS) break;
        }
        return out;
    }

    public synchronized Optional<Photo> find(String id) {
        Entry e = live(id);
        return e == null ? Optional.empty() : Optional.of(new Photo(id, e.source()));
    }

    public Optional<PhotoFetcher.Image> image(String id) {
        Entry e;
        synchronized (this) { e = live(id); }
        return e == null ? Optional.empty() : fetcher.fetch(e.thumbnail());
    }

    /** 방에서 계속 쓰는 사진은 유효 기간을 늘린다. */
    public synchronized void keep(java.util.Collection<String> ids) {
        Instant until = clock.instant().plus(TTL);
        for (String id : ids) entries.computeIfPresent(id, (k, e) -> new Entry(e.thumbnail(), e.source(), until));
    }

    public synchronized void sweep() {
        Instant now = clock.instant();
        entries.values().removeIf(e -> !now.isBefore(e.expires()));
    }

    private synchronized Photo register(URI thumb, String source) {
        sweep();
        while (entries.size() >= MAX_ENTRIES) entries.remove(entries.keySet().iterator().next());
        byte[] raw = new byte[16];
        IDS.nextBytes(raw);
        String id = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        entries.put(id, new Entry(thumb, source, clock.instant().plus(TTL)));
        return new Photo(id, source);
    }

    private Entry live(String id) {
        Entry e = id == null ? null : entries.get(id);
        return e == null || !clock.instant().isBefore(e.expires()) ? null : e;
    }

    /** https이고 허용 호스트이며 사용자 정보·특이 포트가 없는 주소만. */
    URI allowed(String raw) {
        try {
            URI u = new URI(raw);
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getRawUserInfo() != null) return null;
            if (u.getPort() != -1 && u.getPort() != 443) return null;
            String host = u.getHost();
            return host != null && hosts.contains(host.toLowerCase(Locale.ROOT)) ? u : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** 출처 표시용 사이트 이름(호스트). 주소가 이상하면 빈 값. */
    static String sourceOf(String link) {
        try {
            String host = new URI(link).getHost();
            if (host == null) return "";
            host = host.toLowerCase(Locale.ROOT);
            return host.startsWith("www.") ? host.substring(4) : host;
        } catch (Exception e) {
            return "";
        }
    }

    synchronized int size() { return entries.size(); }

    synchronized Set<String> ids() { return entries.keySet().stream().collect(Collectors.toSet()); }
}
