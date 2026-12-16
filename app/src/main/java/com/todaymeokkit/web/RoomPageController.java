package com.todaymeokkit.web;

import com.todaymeokkit.api.ApiException;
import com.todaymeokkit.config.AppProperties;
import com.todaymeokkit.domain.Actor;
import com.todaymeokkit.domain.RoomCode;
import com.todaymeokkit.service.RoomService;
import com.todaymeokkit.service.RoomTimerService;
import com.todaymeokkit.service.RoomSummary;
import com.todaymeokkit.service.RoomView;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import java.util.Optional;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

/** 방 만들기·입장·진행 HTML 화면 (MVC 폼). 진행 중 상태 갱신은 room.js가 REST로 한다. */
@Controller
public class RoomPageController {
    private final RoomService rooms;
    private final ActorResolver actors;
    private final MessageSource messages;
    private final AppProperties props;
    private final RoomTimerService timers;
    private final ServerText text;

    public RoomPageController(RoomService rooms, ActorResolver actors, MessageSource messages, AppProperties props,
                              RoomTimerService timers, ServerText text) {
        this.text = text;
        this.timers = timers;
        this.rooms = rooms;
        this.actors = actors;
        this.messages = messages;
        this.props = props;
    }

    @GetMapping("/rooms/new")
    public String newRoom(Model model) {
        ActorResolver.account().ifPresent(a -> model.addAttribute("nickname", a.getDisplayName()));
        return "rooms/new";
    }

    @PostMapping("/rooms")
    public String create(@RequestParam(name = "nickname", defaultValue = "") String nickname, Locale locale, Model model,
                         HttpServletRequest req, HttpServletResponse res) {
        try {
            RoomView view = rooms.create(actors.currentOrIssue(req, res), nickname,
                    messages.getMessage("room.defaultTitle", null, locale));
            return "redirect:/rooms/" + view.code();
        } catch (ApiException e) {
            model.addAttribute("nickname", nickname);
            model.addAttribute("error", text.translate(e.getMessage(), locale));
            res.setStatus(e.status().value());
            return "rooms/new";
        }
    }

    /** 홈의 '초대 링크 또는 코드 입력'. 링크 전체나 코드만 붙여 넣어도 된다. */
    @GetMapping("/join")
    public String joinByInput(@RequestParam(name = "code", defaultValue = "") String code) {
        return RoomCode.parse(code).map(c -> "redirect:/join/" + c).orElse("redirect:/?joinError=1");
    }

    @GetMapping("/join/{code}")
    public String joinForm(@PathVariable("code") String code, Model model, HttpServletRequest req,
                           HttpServletResponse res) {
        Optional<String> canonical = RoomCode.parse(code);
        if (canonical.isEmpty()) return notice(model, res, HttpStatus.NOT_FOUND, "notice.notFound");
        if (!canonical.get().equals(code)) return "redirect:/join/" + canonical.get();

        timers.applyDue(code);
        Actor actor = actors.current(req);
        if (rooms.isParticipant(actor, code)) return "redirect:/rooms/" + code;
        RoomSummary room;
        try {
            room = rooms.summary(actor, code);
        } catch (ApiException e) {
            return notice(model, res, HttpStatus.NOT_FOUND, "notice.notFound");
        }
        if ("CLOSED".equals(room.state())) return notice(model, res, HttpStatus.OK, "notice.closed");
        if (!"LOBBY".equals(room.state())) return notice(model, res, HttpStatus.CONFLICT, "notice.started");
        model.addAttribute("room", room);
        ActorResolver.account().ifPresent(a -> model.addAttribute("nickname", a.getDisplayName()));
        return "rooms/join";
    }

    @PostMapping("/join/{code}")
    public String join(@PathVariable("code") String code, @RequestParam(name = "nickname", defaultValue = "") String nickname, Model model,
                       Locale locale, HttpServletRequest req, HttpServletResponse res) {
        try {
            timers.applyDue(code);
            rooms.join(actors.currentOrIssue(req, res), code, nickname);
            return "redirect:/rooms/" + code;
        } catch (ApiException e) {
            return switch (e.code()) {
                case "ROOM_NOT_FOUND" -> notice(model, res, HttpStatus.NOT_FOUND, "notice.notFound");
                case "ROOM_CLOSED" -> notice(model, res, HttpStatus.OK, "notice.closed");
                case "ROOM_ALREADY_STARTED" -> notice(model, res, HttpStatus.CONFLICT, "notice.started");
                default -> {
                    model.addAttribute("room", rooms.summary(actors.current(req), code));
                    model.addAttribute("nickname", nickname);
                    model.addAttribute("error", text.translate(e.getMessage(), locale));
                    res.setStatus(e.status().value());
                    yield "rooms/join";
                }
            };
        }
    }

    @GetMapping("/rooms/{code}")
    public String room(@PathVariable("code") String code, Model model, HttpServletRequest req) {
        if (!rooms.isParticipant(actors.current(req), code)) return "redirect:/join/" + code;
        model.addAttribute("code", code);
        model.addAttribute("minMembers", props.room().minMembers());
        return "rooms/room";
    }

    @GetMapping("/me/rooms/{code}/save")
    public String saveForm(@PathVariable("code") String code, Model model, HttpServletRequest req,
                           HttpServletResponse res) {
        RoomView view;
        try {
            view = rooms.get(actors.current(req), code);
        } catch (ApiException e) { // 참가하지 않은 방·없는 방: 500 대신 입장 안내로 (B3 QA)
            return "redirect:/rooms/" + code;
        }
        if (!view.self().host() || !"CLOSED".equals(view.state()) || view.groupId() != null)
            return "redirect:/rooms/" + code;
        model.addAttribute("code", code);
        model.addAttribute("name", view.title());
        return "rooms/save";
    }

    @PostMapping("/me/rooms/{code}/save")
    public String save(@PathVariable("code") String code, @RequestParam(name = "name", defaultValue = "") String name,
                       Model model, Locale locale, HttpServletRequest req, HttpServletResponse res) {
        try {
            String id = rooms.saveNewGroup(actors.current(req), code, name);
            return "redirect:/groups/" + id;
        } catch (ApiException e) {
            model.addAttribute("code", code);
            model.addAttribute("name", name);
            model.addAttribute("error", text.translate(e.getMessage(), locale));
            res.setStatus(e.status().value());
            return "rooms/save";
        }
    }

    private static String notice(Model model, HttpServletResponse res, HttpStatus status, String messageKey) {
        res.setStatus(status.value());
        model.addAttribute("noticeKey", messageKey);
        return "rooms/notice";
    }
}
