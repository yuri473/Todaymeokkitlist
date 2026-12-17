package com.todaymeokkit.web;

import com.todaymeokkit.account.AccountPrincipal;
import com.todaymeokkit.account.GroupService;
import com.todaymeokkit.api.ApiException;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/** 내 메뉴 목록·모임·초대 화면 (로그인 계정 전용). */
@Controller
public class GroupPageController {
    private final GroupService groups;
    private final ServerText text;

    public GroupPageController(GroupService groups, ServerText text) {
        this.groups = groups;
        this.text = text;
    }

    @GetMapping("/me/lists")
    public String lists(@AuthenticationPrincipal AccountPrincipal user, Model model) {
        model.addAttribute("groups", groups.mine(user.getId()));
        return "groups/lists";
    }

    @PostMapping("/me/lists")
    public String create(@AuthenticationPrincipal AccountPrincipal user,
                         @RequestParam(name = "name", defaultValue = "") String name, Model model,
                         java.util.Locale locale, HttpServletResponse res) {
        try {
            return "redirect:/groups/" + groups.create(user.getId(), name).id();
        } catch (ApiException e) {
            model.addAttribute("groups", groups.mine(user.getId()));
            model.addAttribute("error", text.translate(e.getMessage(), locale));
            model.addAttribute("name", name);
            res.setStatus(400);
            return "groups/lists";
        }
    }

    @GetMapping("/groups/{id}")
    public String group(@AuthenticationPrincipal AccountPrincipal user, @PathVariable("id") String id, Model model,
                        HttpServletResponse res) {
        try {
            GroupService.Detail d = groups.detail(user.getId(), id);
            model.addAttribute("group", d);
            model.addAttribute("me", user.getId().toString());
            return "groups/detail";
        } catch (ApiException e) {
            res.setStatus(e.status().value());
            model.addAttribute("noticeKey", "group.notFound");
            return "rooms/notice";
        }
    }

    /** 초대 링크: 로그인 후 안내를 보고 '모임 가입'을 누른다 (비로그인은 로그인 뒤 이 화면으로 돌아온다). */
    @GetMapping("/group-invites/{token}")
    public String invite(@AuthenticationPrincipal AccountPrincipal user, @PathVariable("token") String token, Model model,
                         HttpServletResponse res) {
        try {
            GroupService.InvitePreview p = groups.preview(user.getId(), token);
            if (p.member()) return "redirect:/groups/" + p.groupId();
            model.addAttribute("invite", p);
            model.addAttribute("token", token);
            return "groups/invite";
        } catch (ApiException e) {
            return inviteUnusable(e, model, res);
        }
    }

    @PostMapping("/group-invites/{token}")
    public String accept(@AuthenticationPrincipal AccountPrincipal user, @PathVariable("token") String token, Model model,
                         HttpServletResponse res) {
        try {
            return "redirect:/groups/" + groups.accept(user.getId(), token).groupId();
        } catch (ApiException e) {
            return inviteUnusable(e, model, res);
        }
    }

    /** 만료(410)와 없음·교체됨(404)을 구분해 안내한다. 둘 다 모임장에게 새 링크를 받으라고 알려 준다. */
    private static String inviteUnusable(ApiException e, Model model, HttpServletResponse res) {
        boolean expired = "INVITE_EXPIRED".equals(e.code());
        res.setStatus(expired ? 410 : 404);
        model.addAttribute("noticeKey", expired ? "group.inviteExpired" : "group.inviteInvalid");
        return "rooms/notice";
    }
}
