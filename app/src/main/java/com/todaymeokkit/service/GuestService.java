package com.todaymeokkit.service;

import com.todaymeokkit.config.AppProperties;
import com.todaymeokkit.domain.GuestIdentity;
import com.todaymeokkit.repository.GuestIdentityRepository;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 게스트 신원 발급·확인 (명세 §3).
 * - 최초 "쓰기"에서만 32바이트 CSPRNG 토큰 발급
 * - 쿠키: HttpOnly, SameSite=Lax, HTTPS면 Secure
 * - DB에는 SHA-256 해시만 저장, 7일 유휴 만료
 */
@Service
public class GuestService {
    public static final String COOKIE = "TMK_GUEST";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final GuestIdentityRepository guests;
    private final Clock clock;
    private final AppProperties props;

    public GuestService(GuestIdentityRepository guests, Clock clock, AppProperties props) {
        this.guests = guests;
        this.clock = clock;
        this.props = props;
    }

    /** 쿠키의 유효한 게스트. 없거나 만료·계정 귀속이면 empty. 읽기 전용(발급하지 않음). */
    @Transactional(readOnly = true)
    public Optional<GuestIdentity> resolve(HttpServletRequest request) {
        String token = readCookie(request);
        if (token == null) return Optional.empty();
        byte[] hash = hash(token);
        if (hash == null) return Optional.empty();
        Instant now = Instant.now(clock);
        return guests.findByTokenHash(hash).filter(g -> g.usableAt(now));
    }

    /** 쓰기 요청용: 유효한 게스트가 없으면 새로 발급하고 쿠키를 붙인다. */
    @Transactional
    public GuestIdentity resolveOrIssue(HttpServletRequest request, HttpServletResponse response) {
        Optional<GuestIdentity> existing = resolve(request);
        if (existing.isPresent()) return existing.get();

        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        GuestIdentity guest = guests.save(new GuestIdentity(hash(token), expiryFrom(Instant.now(clock))));

        ResponseCookie cookie = ResponseCookie.from(COOKIE, token)
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .path("/")
                .maxAge(Duration.ofDays(365)) // 실제 만료는 서버의 expires_at이 결정
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
        return guest;
    }

    /** 성공한 게스트 진행 행동에서 유휴 만료를 연장한다. 호출자의 트랜잭션 안에서 실행. */
    public void touch(Long guestId) {
        if (guestId == null) return;
        guests.findById(guestId).ifPresent(g -> g.extendUntil(expiryFrom(Instant.now(clock))));
    }

    private Instant expiryFrom(Instant now) {
        return now.plus(Duration.ofDays(props.guest().idleDays()));
    }

    private static String readCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) return null;
        for (Cookie c : cookies) {
            if (COOKIE.equals(c.getName())) return c.getValue();
        }
        return null;
    }

    static byte[] hash(String token) {
        if (token == null || token.length() != 43) return null; // 32바이트 base64url 길이
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
