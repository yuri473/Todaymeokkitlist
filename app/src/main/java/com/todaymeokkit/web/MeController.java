package com.todaymeokkit.web;

import com.todaymeokkit.account.AccountPrincipal;
import com.todaymeokkit.account.LoginHandlers;
import com.todaymeokkit.account.MyRoomsService;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/** 내 기록 (로그인 계정 전용). */
@Controller
public class MeController {
    private final MyRoomsService myRooms;

    public MeController(MyRoomsService myRooms) {
        this.myRooms = myRooms;
    }

    @GetMapping("/me/rooms")
    public String rooms(@AuthenticationPrincipal AccountPrincipal user, Model model, HttpSession session) {
        Object imported = session.getAttribute(LoginHandlers.IMPORTED_ATTR);
        if (imported != null) {
            session.removeAttribute(LoginHandlers.IMPORTED_ATTR); // 한 번만 보여 준다
            model.addAttribute("importedRooms", imported);
        }
        model.addAttribute("history", myRooms.history(user.getId()));
        model.addAttribute("displayName", user.getDisplayName());
        return "me/rooms";
    }

    @GetMapping("/api/me/rooms")
    @ResponseBody
    public MyRoomsService.History roomsApi(@AuthenticationPrincipal AccountPrincipal user) {
        return myRooms.history(user.getId());
    }
}
