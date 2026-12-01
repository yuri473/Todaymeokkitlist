package com.todaymeokkit.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** HTML 화면 컨트롤러 (명세 §8 HTML GET 목록). 방·투표 화면은 단계별로 추가한다. */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "home";
    }

    @GetMapping("/login")
    public String login() {
        return "auth/login";
    }

    @GetMapping("/signup")
    public String signupForm() {
        return "auth/signup";
    }
}
