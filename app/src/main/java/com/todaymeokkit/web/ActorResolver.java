package com.todaymeokkit.web;

import com.todaymeokkit.account.AccountPrincipal;
import com.todaymeokkit.domain.Actor;
import com.todaymeokkit.service.GuestService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 요청의 신원(Actor)을 정한다. 로그인 상태면 계정, 아니면 게스트 토큰.
 * 로그인한 동안에는 게스트 토큰을 쓰거나 발급하지 않는다.
 */
@Component
public class ActorResolver {
    private final GuestService guests;

    public ActorResolver(GuestService guests) {
        this.guests = guests;
    }

    public static Optional<AccountPrincipal> account() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof AccountPrincipal p ? Optional.of(p) : Optional.empty();
    }

    /** 읽기 요청: 쿠키가 없으면 익명(발급하지 않음). */
    public Actor current(HttpServletRequest request) {
        Optional<AccountPrincipal> user = account();
        if (user.isPresent()) return Actor.user(user.get().getId());
        return guests.resolve(request).map(g -> Actor.guest(g.getId())).orElse(new Actor(null, null));
    }

    /** 쓰기 요청: 게스트 신원이 없으면 발급한다. */
    public Actor currentOrIssue(HttpServletRequest request, HttpServletResponse response) {
        Optional<AccountPrincipal> user = account();
        if (user.isPresent()) return Actor.user(user.get().getId());
        return Actor.guest(guests.resolveOrIssue(request, response).getId());
    }

    /** 계정이면 기본 닉네임으로 표시명을 쓴다 (명세 §8 POST /api/rooms). */
    public static String nicknameOrDisplayName(String nickname) {
        if (nickname != null && !nickname.isBlank()) return nickname;
        return account().map(AccountPrincipal::getDisplayName).orElse(nickname);
    }
}
