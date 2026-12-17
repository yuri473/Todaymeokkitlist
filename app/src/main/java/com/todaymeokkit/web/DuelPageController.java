package com.todaymeokkit.web;

import com.todaymeokkit.account.AccountPrincipal;
import com.todaymeokkit.domain.RoomCode;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * 메뉴 배틀 화면 (design/b-screens B1~B10, 경로 /duels: D4). 로그인 없이 쓸 수 있다.
 * 로그인한 사용자는 세션의 표시 이름을 기본 닉네임으로만 쓴다(DB 조회 없음).
 */
@Controller
public class DuelPageController {

    @GetMapping("/duels")
    public String entry(@AuthenticationPrincipal AccountPrincipal user, Model model) {
        model.addAttribute("defaultNickname", user == null ? "" : user.getDisplayName());
        return "duels/index";
    }

    /** 진입 화면의 '입장': 붙여 넣은 링크나 코드를 정규화해 방으로 보낸다. */
    @GetMapping("/duels/join")
    public String join(@org.springframework.web.bind.annotation.RequestParam(name = "code", defaultValue = "") String code) {
        return RoomCode.parse(code).map(c -> "redirect:/duels/" + c).orElse("redirect:/duels?joinError");
    }

    /** 초대 링크. 코드 모양이 아니면 정규화해 보고, 그래도 아니면 404. 방이 없으면 화면이 안내한다. */
    @GetMapping("/duels/{code}")
    public String room(@PathVariable("code") String code, @AuthenticationPrincipal AccountPrincipal user, Model model) {
        String parsed = RoomCode.parse(code).orElseThrow(() ->
                new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND));
        if (!parsed.equals(code)) return "redirect:/duels/" + parsed;
        model.addAttribute("code", parsed);
        model.addAttribute("defaultNickname", user == null ? "" : user.getDisplayName());
        return "duels/room";
    }
}
