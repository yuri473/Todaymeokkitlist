package com.todaymeokkit.config;

import com.todaymeokkit.api.ApiError;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter.ReferrerPolicy;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

/**
 * 접근 제어 (명세 §3, §9).
 * - 게스트: 홈·방 생성/입장·독립 게임·방 API (방 단위 권한은 Service에서 다시 검사)
 * - 로그인 계정: 내 기록, 개인 목록, 모임
 * - 모든 쓰기 요청 CSRF. Fetch는 화면의 meta 토큰을 X-XSRF-TOKEN 헤더로 보낸다.
 * - /api/** 의 인증·CSRF 실패는 HTML 대신 JSON 오류로 응답한다.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper mapper) throws Exception {
        RequestMatcher api = PathPatternRequestMatcher.withDefaults().matcher("/api/**");
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/", "/rooms/**", "/rooms", "/join", "/join/**", "/signup", "/login",
                        "/group-invites/**", "/games/**", "/css/**", "/js/**", "/favicon.ico", "/error").permitAll()
                .requestMatchers("/api/rooms", "/api/rooms/**").permitAll()
                .requestMatchers("/me/**", "/groups/**", "/api/me/**", "/api/groups/**",
                        "/api/group-invites/**").authenticated()
                .anyRequest().denyAll())
            .csrf(csrf -> csrf
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler()))
            .exceptionHandling(ex -> ex
                .defaultAuthenticationEntryPointFor((req, res, e) ->
                        writeJson(res, mapper, 401, "LOGIN_REQUIRED", "로그인이 필요해요."), api)
                .defaultAccessDeniedHandlerFor((req, res, e) ->
                        writeJson(res, mapper, 403, "FORBIDDEN", "요청을 처리할 수 없어요. 새로고침 후 다시 시도해 주세요."), api))
            .formLogin(form -> form
                .loginPage("/login")
                .defaultSuccessUrl("/", false)
                .permitAll())
            .logout(logout -> logout
                .logoutUrl("/logout") // POST 전용 (CSRF 활성 시 기본)
                .logoutSuccessUrl("/"))
            .sessionManagement(s -> s.sessionFixation(f -> f.changeSessionId()))
            .headers(h -> h
                .contentSecurityPolicy(csp -> csp.policyDirectives(
                        "default-src 'self'; img-src 'self' data:; object-src 'none'; frame-ancestors 'none'; base-uri 'self'; form-action 'self'"))
                .referrerPolicy(r -> r.policy(ReferrerPolicy.NO_REFERRER)));
        return http.build();
    }

    private static void writeJson(HttpServletResponse res, ObjectMapper mapper, int status, String code,
                                  String message) throws java.io.IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        mapper.writeValue(res.getWriter(), ApiError.of(code, message, Map.of(), MDC.get(RequestIdFilter.MDC_KEY)));
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
