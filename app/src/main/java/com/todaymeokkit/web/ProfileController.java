package com.todaymeokkit.web;

import com.todaymeokkit.account.AccountPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * 프로필 탭 셸 (UX U14). 이미 있는 기능(로그인·가입·로그아웃·언어)만 모아 보여 준다.
 * 계정 정보 수정 등 계정 관리 기능은 B 담당이며 이 화면에 추가한다.
 */
@Controller
public class ProfileController {
    @GetMapping("/profile")
    public String profile(@AuthenticationPrincipal AccountPrincipal user, Model model) {
        if (user != null) {
            model.addAttribute("displayName", user.getDisplayName());
            model.addAttribute("username", user.getUsername());
        }
        return "profile";
    }
}
