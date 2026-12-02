package com.todaymeokkit.web;

import com.todaymeokkit.domain.Actor;
import com.todaymeokkit.service.GuestService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

/**
 * 요청의 신원(Actor)을 정한다.
 * TODO(3단계 계정): 로그인 상태면 Actor.user(...)를 돌려준다.
 */
@Component
public class ActorResolver {
    private final GuestService guests;

    public ActorResolver(GuestService guests) {
        this.guests = guests;
    }

    /** 읽기 요청: 쿠키가 없으면 익명(발급하지 않음). */
    public Actor current(HttpServletRequest request) {
        return guests.resolve(request).map(g -> Actor.guest(g.getId())).orElse(new Actor(null, null));
    }

    /** 쓰기 요청: 게스트 신원이 없으면 발급한다. */
    public Actor currentOrIssue(HttpServletRequest request, HttpServletResponse response) {
        return Actor.guest(guests.resolveOrIssue(request, response).getId());
    }
}
