package com.todaymeokkit.web;

import com.todaymeokkit.account.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** 회원가입·로그인 화면 (MVC 폼). 로그인 처리 자체는 Spring Security가 한다. */
@Controller
public class AuthController {
    private final AccountService accounts;

    public AuthController(AccountService accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/login")
    public String login() {
        if (ActorResolver.account().isPresent()) return "redirect:/me/rooms";
        return "auth/login";
    }

    @GetMapping("/signup")
    public String signupForm() {
        if (ActorResolver.account().isPresent()) return "redirect:/me/rooms";
        return "auth/signup";
    }

    @PostMapping("/signup")
    public String signup(@RequestParam(name = "username", defaultValue = "") String username,
                         @RequestParam(name = "displayName", defaultValue = "") String displayName,
                         @RequestParam(name = "password", defaultValue = "") String password,
                         @RequestParam(name = "passwordConfirm", defaultValue = "") String passwordConfirm,
                         Model model, RedirectAttributes redirect, HttpServletResponse res) {
        try {
            accounts.signup(username.strip(), displayName, password, passwordConfirm);
        } catch (AccountService.SignupException e) {
            model.addAttribute("username", username);
            model.addAttribute("displayName", displayName);
            model.addAttribute("errors", e.errors()); // 비밀번호는 다시 채우지 않는다
            res.setStatus(400);
            return "auth/signup";
        }
        redirect.addAttribute("signedUp", "");
        redirect.addAttribute("username", username.strip());
        return "redirect:/login";
    }
}
