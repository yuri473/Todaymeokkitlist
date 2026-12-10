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
    private final com.todaymeokkit.service.CsvExportService csv;

    public MeController(MyRoomsService myRooms, com.todaymeokkit.service.CsvExportService csv) {
        this.myRooms = myRooms;
        this.csv = csv;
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

    @GetMapping("/api/me/rooms/{code}/result.csv")
    @ResponseBody
    public org.springframework.http.ResponseEntity<byte[]> download(
            @AuthenticationPrincipal AccountPrincipal user,
            @org.springframework.web.bind.annotation.PathVariable("code") String code, java.util.Locale locale) {
        byte[] body = csv.historyCsv(com.todaymeokkit.domain.Actor.user(user.getId()), code, locale);
        return org.springframework.http.ResponseEntity.ok()
                .contentType(org.springframework.http.MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header("Content-Disposition", "attachment; filename=menu-result-" + code + ".csv")
                .cacheControl(org.springframework.http.CacheControl.noStore()).body(body);
    }

    @GetMapping("/api/me/rooms")
    @ResponseBody
    public MyRoomsService.History roomsApi(@AuthenticationPrincipal AccountPrincipal user) {
        return myRooms.history(user.getId());
    }
}
