package com.todaymeokkit.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** 홈 화면. 로그인 안내는 홈에 두지 않고 '내 기록'을 열 때만 보인다 (명세 §1). */
@Controller
public class HomeController {
    @GetMapping("/")
    public String home() {
        return "home";
    }
}
