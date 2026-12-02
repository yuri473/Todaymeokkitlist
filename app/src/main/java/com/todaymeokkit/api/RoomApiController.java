package com.todaymeokkit.api;

import com.todaymeokkit.api.dto.NicknameRequest;
import com.todaymeokkit.api.dto.SettingsRequest;
import com.todaymeokkit.api.dto.VersionRequest;
import com.todaymeokkit.service.RoomService;
import com.todaymeokkit.service.RoomSummary;
import com.todaymeokkit.service.RoomView;
import com.todaymeokkit.web.ActorResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** 방 REST API (명세 §8). R = /api/rooms/{code} */
@RestController
@RequestMapping("/api/rooms")
public class RoomApiController {
    private final RoomService rooms;
    private final ActorResolver actors;
    private final MessageSource messages;

    public RoomApiController(RoomService rooms, ActorResolver actors, MessageSource messages) {
        this.rooms = rooms;
        this.actors = actors;
        this.messages = messages;
    }

    @PostMapping
    public ResponseEntity<RoomView> create(@Valid @RequestBody NicknameRequest body, Locale locale,
                                           HttpServletRequest req, HttpServletResponse res) {
        RoomView view = rooms.create(actors.currentOrIssue(req, res), body.nickname(),
                messages.getMessage("room.defaultTitle", null, locale));
        return ResponseEntity.created(URI.create("/api/rooms/" + view.code())).body(view);
    }

    @GetMapping("/active")
    public List<RoomSummary> active(HttpServletRequest req) {
        return rooms.activeRooms(actors.current(req));
    }

    @PostMapping("/{code}/participants")
    public ResponseEntity<RoomView> join(@PathVariable("code") String code, @Valid @RequestBody NicknameRequest body,
                                         HttpServletRequest req, HttpServletResponse res) {
        RoomService.JoinResult result = rooms.join(actors.currentOrIssue(req, res), code, body.nickname());
        return result.created()
                ? ResponseEntity.created(URI.create("/api/rooms/" + code)).body(result.room())
                : ResponseEntity.ok(result.room());
    }

    @GetMapping("/{code}")
    public RoomView get(@PathVariable("code") String code, HttpServletRequest req) {
        return rooms.get(actors.current(req), code);
    }

    @PostMapping("/{code}/heartbeat")
    public ResponseEntity<Void> heartbeat(@PathVariable("code") String code, HttpServletRequest req) {
        rooms.heartbeat(actors.current(req), code);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{code}/host-claims")
    public RoomView claimHost(@PathVariable("code") String code, HttpServletRequest req) {
        return rooms.claimHost(actors.current(req), code);
    }

    @PutMapping("/{code}/settings")
    public RoomView settings(@PathVariable("code") String code, @Valid @RequestBody SettingsRequest body,
                             HttpServletRequest req) {
        return rooms.updateSettings(actors.current(req), code, body.title(), body.stateVersion());
    }

    @PostMapping("/{code}/start")
    public RoomView start(@PathVariable("code") String code, @RequestBody(required = false) VersionRequest body,
                          HttpServletRequest req) {
        return rooms.start(actors.current(req), code, body == null ? null : body.stateVersion());
    }
}
