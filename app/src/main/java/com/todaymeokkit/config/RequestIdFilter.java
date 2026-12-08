package com.todaymeokkit.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 요청마다 requestId를 붙이고 결과·처리시간을 로그로 남긴다 (명세 §9).
 * 토큰·쿠키·비밀번호·표 내용은 로그에 남기지 않는다.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {
    public static final String MDC_KEY = "requestId";
    /** 오류 화면(ERROR 디스패치)에서도 같은 ID를 쓰도록 요청 속성으로도 남긴다. */
    public static final String ATTR = RequestIdFilter.class.getName() + ".id";
    private static final java.util.regex.Pattern SECRET_PATH =
            java.util.regex.Pattern.compile("^(/group-invites/)[^/]+");
    private static final Logger log = LoggerFactory.getLogger("access");

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String requestId = UUID.randomUUID().toString();
        long start = System.nanoTime();
        MDC.put(MDC_KEY, requestId);
        req.setAttribute(ATTR, requestId);
        res.setHeader("X-Request-Id", requestId);
        try {
            chain.doFilter(req, res);
        } finally {
            long ms = (System.nanoTime() - start) / 1_000_000;
            // 쿼리 문자열은 남기지 않고, 경로 속 초대 토큰은 가린다 (명세 §9)
            log.info("{} {} -> {} ({} ms)", req.getMethod(), maskPath(req.getRequestURI()), res.getStatus(), ms);
            MDC.remove(MDC_KEY);
        }
    }

    static String maskPath(String uri) {
        return uri == null ? "" : SECRET_PATH.matcher(uri).replaceFirst("$1***");
    }
}
