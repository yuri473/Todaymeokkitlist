package com.todaymeokkit.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.todaymeokkit.api.ApiError;
import com.todaymeokkit.web.ServerText;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.LocaleResolver;

/**
 * 방 만들기·입장 요청 제한: IP당 1분에 20회 (명세 §9). 초과하면 429.
 * 단일 서버 메모리 기준(슬라이딩 윈도). 로그인 실패 제한은 LoginAttemptLimiter.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {
    static final Duration WINDOW = Duration.ofMinutes(1);
    private static final Pattern LIMITED = Pattern.compile(
            "^(/api/rooms|/api/rooms/[^/]+/participants|/api/duels|/api/duels/[^/]+/players|/rooms|/join/[^/]+)$");

    private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();
    private final Clock clock;
    private final ObjectMapper mapper;
    private final ServerText text;
    private final LocaleResolver locales;
    private final int limit;

    public RateLimitFilter(Clock clock, ObjectMapper mapper, ServerText text, LocaleResolver locales, AppProperties props) {
        this.limit = props.rateLimit().createJoinPerMinute();
        this.clock = clock;
        this.mapper = mapper;
        this.text = text;
        this.locales = locales;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest req) {
        String path = req.getRequestURI().substring(req.getContextPath().length());
        return !"POST".equals(req.getMethod()) || !LIMITED.matcher(path).matches();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (allow(req.getRemoteAddr())) {
            chain.doFilter(req, res);
            return;
        }
        res.setStatus(429);
        res.setHeader("Retry-After", String.valueOf(WINDOW.toSeconds()));
        String message = text.translate("요청이 너무 많아요. 잠시 후 다시 시도해 주세요.", locales.resolveLocale(req));
        if (req.getRequestURI().startsWith(req.getContextPath() + "/api/")) {
            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
            res.setCharacterEncoding("UTF-8");
            mapper.writeValue(res.getWriter(), ApiError.of("RATE_LIMITED", message, Map.of(), MDC.get(RequestIdFilter.MDC_KEY)));
        } else {
            res.setContentType("text/plain;charset=UTF-8");
            res.getWriter().write(message);
        }
    }

    boolean allow(String ip) {
        Instant now = Instant.now(clock);
        Deque<Instant> q = hits.computeIfAbsent(ip, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && !q.peekFirst().isAfter(now.minus(WINDOW))) q.pollFirst();
            if (q.size() >= limit) return false;
            q.addLast(now);
            return true;
        }
    }

    /** 테스트에서 IP별 기록을 비운다. */
    public void reset() {
        hits.clear();
    }
}
