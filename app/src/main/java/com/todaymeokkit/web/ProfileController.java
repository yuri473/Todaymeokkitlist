package com.todaymeokkit.web;

import com.todaymeokkit.account.AccountPrincipal;
import com.todaymeokkit.account.AccountService;
import com.todaymeokkit.domain.AppUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 프로필 탭 셸 (UX U14). 이미 있는 기능(로그인·가입·로그아웃·언어)과
 * 회원 닉네임 저장(UX C3, B 추가분)만 둔다. 계정 삭제 등 확정되지 않은 기능은 넣지 않는다.
 */
@Controller
public class ProfileController {
    private final AccountService accounts;
    private final SecurityContextRepository contexts = new HttpSessionSecurityContextRepository();

    public ProfileController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/profile")
    public String profile(@AuthenticationPrincipal AccountPrincipal user, Model model) {
        if (user != null) {
            model.addAttribute("displayName", user.getDisplayName());
            model.addAttribute("username", user.getUsername());
            if (!model.containsAttribute("nickname")) model.addAttribute("nickname", user.getDisplayName());
        }
        return "profile";
    }

    /** 닉네임 저장. 성공하면 세션의 로그인 정보도 바꿔 새 방부터 바로 쓰이게 한다. */
    @PostMapping("/profile")
    public String rename(@AuthenticationPrincipal AccountPrincipal user,
                         @RequestParam(name = "displayName", required = false) String displayName,
                         Model model, HttpServletRequest req, HttpServletResponse res) {
        if (user == null) return "redirect:/login";
        try {
            AppUser saved = accounts.rename(user.getId(), displayName);
            AccountPrincipal fresh = new AccountPrincipal(saved);
            fresh.eraseCredentials();
            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(fresh, null, fresh.getAuthorities()));
            SecurityContextHolder.setContext(context);
            contexts.saveContext(context, req, res);
            return "redirect:/profile?saved";
        } catch (AccountService.SignupException e) {
            res.setStatus(HttpStatus.BAD_REQUEST.value());
            model.addAttribute("nickname", displayName);
            model.addAttribute("nicknameError", e.errors().get("displayName"));
            return profile(user, model);
        }
    }
}
