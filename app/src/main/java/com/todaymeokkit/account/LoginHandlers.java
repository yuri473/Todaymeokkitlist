package com.todaymeokkit.account;

import com.todaymeokkit.service.GuestService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** 로그인 성공·실패 처리와 실패 횟수 제한. */
@Component
public class LoginHandlers {
    public static final String IMPORTED_ATTR = "importedRooms";
    private static final Logger log = LoggerFactory.getLogger(LoginHandlers.class);

    private final GuestService guests;
    private final GuestImportService importer;
    private final LoginAttemptLimiter limiter;

    public LoginHandlers(GuestService guests, GuestImportService importer, LoginAttemptLimiter limiter) {
        this.guests = guests;
        this.importer = importer;
        this.limiter = limiter;
    }

    /**
     * 성공: 이 브라우저의 게스트 활동을 가져오고 게스트 쿠키를 지운 뒤 원래 가려던 곳으로.
     * 가져오기가 실패해도 로그인은 유지하고, 토큰이 그대로 남아 다음 로그인에서 다시 시도된다.
     */
    public SavedRequestAwareAuthenticationSuccessHandler successHandler() {
        SavedRequestAwareAuthenticationSuccessHandler delegate = new SavedRequestAwareAuthenticationSuccessHandler() {
            @Override
            public void onAuthenticationSuccess(HttpServletRequest req, HttpServletResponse res, Authentication auth)
                    throws ServletException, IOException {
                AccountPrincipal user = (AccountPrincipal) auth.getPrincipal();
                limiter.reset(req.getRemoteAddr(), user.getUsername());
                guests.resolve(req).ifPresent(g -> {
                    try {
                        int n = importer.importGuest(g.getId(), user.getId());
                        req.getSession().setAttribute(IMPORTED_ATTR, n);
                        clearGuestCookie(req, res);
                    } catch (RuntimeException e) {
                        log.error("guest import failed user={}", user.getId(), e);
                    }
                });
                super.onAuthenticationSuccess(req, res, auth);
            }
        };
        delegate.setDefaultTargetUrl("/me/rooms");
        return delegate;
    }

    public AuthenticationFailureHandler failureHandler() {
        return (HttpServletRequest req, HttpServletResponse res, AuthenticationException e) -> {
            limiter.recordFailure(req.getRemoteAddr(), req.getParameter("username"));
            String username = req.getParameter("username");
            res.sendRedirect(req.getContextPath() + "/login?error"
                    + (username != null && AccountService.USERNAME.matcher(username).matches() ? "&username=" + username : ""));
        };
    }

    /** POST /login 직전에 실패 횟수를 검사한다. */
    public OncePerRequestFilter limitFilter() {
        return new OncePerRequestFilter() {
            @Override
            protected boolean shouldNotFilter(HttpServletRequest req) {
                return !("POST".equals(req.getMethod()) && (req.getContextPath() + "/login").equals(req.getRequestURI()));
            }

            @Override
            protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                    throws ServletException, IOException {
                if (limiter.isBlocked(req.getRemoteAddr(), req.getParameter("username"))) {
                    res.sendRedirect(req.getContextPath() + "/login?locked");
                    return;
                }
                chain.doFilter(req, res);
            }
        };
    }

    public static void clearGuestCookie(HttpServletRequest req, HttpServletResponse res) {
        res.addHeader(HttpHeaders.SET_COOKIE, ResponseCookie.from(GuestService.COOKIE, "")
                .httpOnly(true).secure(req.isSecure()).sameSite("Lax").path("/").maxAge(0).build().toString());
    }
}
