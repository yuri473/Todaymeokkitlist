package com.todaymeokkit.api;

import com.todaymeokkit.api.dto.*;
import com.todaymeokkit.domain.Actor;
import com.todaymeokkit.service.*;
import com.todaymeokkit.web.ActorResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** 방 REST API (명세 §8). R = /api/rooms/{code} */
@RestController
@RequestMapping("/api/rooms")
public class RoomApiController {
    private final RoomService rooms;
    private final VotingService voting;
    private final GameService gameService;
    private final RoomTimerService timers;
    private final ActorResolver actors;
    private final MessageSource messages;

    public RoomApiController(RoomService rooms, VotingService voting, GameService gameService,
                             RoomTimerService timers, ActorResolver actors, MessageSource messages) {
        this.gameService = gameService;
        this.rooms = rooms;
        this.voting = voting;
        this.timers = timers;
        this.actors = actors;
        this.messages = messages;
    }

    /** 요청 전에 기한이 지난 전이(유휴 종료 등)를 먼저 커밋한다. */
    private Actor actor(String code, HttpServletRequest req) {
        timers.applyDue(code);
        return actors.current(req);
    }

    // ------------------------------------------------------------ 방·참여

    @PostMapping
    public ResponseEntity<RoomView> create(@Valid @RequestBody NicknameRequest body, Locale locale,
                                           HttpServletRequest req, HttpServletResponse res) {
        RoomView view = rooms.create(actors.currentOrIssue(req, res), ActorResolver.nicknameOrDisplayName(body.nickname()),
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
        timers.applyDue(code);
        RoomService.JoinResult result = rooms.join(actors.currentOrIssue(req, res), code,
                ActorResolver.nicknameOrDisplayName(body.nickname()));
        return result.created()
                ? ResponseEntity.created(URI.create("/api/rooms/" + code)).body(result.room())
                : ResponseEntity.ok(result.room());
    }

    @GetMapping("/{code}")
    public RoomView get(@PathVariable("code") String code, HttpServletRequest req) {
        return rooms.get(actor(code, req), code);
    }

    @PostMapping("/{code}/heartbeat")
    public ResponseEntity<Void> heartbeat(@PathVariable("code") String code, HttpServletRequest req) {
        rooms.heartbeat(actors.current(req), code); // heartbeat는 만료 검사·연장과 무관
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{code}/host-claims")
    public RoomView claimHost(@PathVariable("code") String code, HttpServletRequest req) {
        return rooms.claimHost(actor(code, req), code);
    }

    @PutMapping("/{code}/settings")
    public RoomView settings(@PathVariable("code") String code, @Valid @RequestBody SettingsRequest body,
                             HttpServletRequest req) {
        return rooms.updateSettings(actor(code, req), code, body.title(), body.stateVersion());
    }

    @PostMapping("/{code}/start")
    public RoomView start(@PathVariable("code") String code, @RequestBody(required = false) VersionRequest body,
                          HttpServletRequest req) {
        return rooms.start(actor(code, req), code, body == null ? null : body.stateVersion());
    }

    // ------------------------------------------------------------ 투표

    @GetMapping("/{code}/catalog")
    public CatalogView catalog(@PathVariable("code") String code,
                               @RequestParam(name = "q", required = false) String q,
                               @RequestParam(name = "page", defaultValue = "0") int page,
                               HttpServletRequest req) {
        return voting.catalog(actor(code, req), code, q, page);
    }

    @PostMapping("/{code}/phases/{phaseId}/ballots")
    public ResponseEntity<RoomView> ballot(@PathVariable("code") String code, @PathVariable("phaseId") String phaseId,
                                           @RequestBody BallotInput body, HttpServletRequest req) {
        VotingService.SubmitResult r = voting.submit(actor(code, req), code, phaseId, body);
        return ResponseEntity.status(r.created() ? HttpStatus.CREATED : HttpStatus.OK).body(r.room());
    }

    @PostMapping("/{code}/phases/{phaseId}/close")
    public RoomView close(@PathVariable("code") String code, @PathVariable("phaseId") String phaseId,
                          @RequestBody(required = false) CloseRequest body, HttpServletRequest req) {
        return voting.closeEarly(actor(code, req), code, phaseId, body != null && body.confirm());
    }

    @PostMapping("/{code}/suggestion-retries")
    public RoomView retry(@PathVariable("code") String code, HttpServletRequest req) {
        return voting.retrySuggestions(actor(code, req), code);
    }

    @PostMapping("/{code}/end")
    public RoomView end(@PathVariable("code") String code, HttpServletRequest req) {
        return voting.endWithoutDecision(actor(code, req), code);
    }

    @PostMapping("/{code}/method")
    public RoomView method(@PathVariable("code") String code, @Valid @RequestBody MethodRequest body,
                           HttpServletRequest req) {
        return voting.chooseMethod(actor(code, req), code, body.method());
    }

    @GetMapping("/{code}/result")
    public ResultView result(@PathVariable("code") String code, HttpServletRequest req) {
        return voting.result(actor(code, req), code);
    }

    // ------------------------------------------------------------ 3차 게임

    @PostMapping("/{code}/game/support")
    public ResponseEntity<RoomView> support(@PathVariable("code") String code,
                                            @RequestBody GameRequests.Support body, HttpServletRequest req) {
        GameService.ActionResult r = gameService.support(actor(code, req), code, body.menuId());
        return ResponseEntity.status(r.created() ? HttpStatus.CREATED : HttpStatus.OK).body(r.room());
    }

    @PostMapping("/{code}/game/ladder-pick")
    public RoomView ladderPick(@PathVariable("code") String code, @RequestBody GameRequests.LadderPick body,
                               HttpServletRequest req) {
        if (body.slot() == null) throw com.todaymeokkit.service.RoomAccess.invalid("slot", "출발 번호를 골라 주세요.");
        return gameService.ladderPick(actor(code, req), code, body.slot());
    }

    @PostMapping("/{code}/game/ready")
    public RoomView ready(@PathVariable("code") String code, HttpServletRequest req) {
        return gameService.ready(actor(code, req), code);
    }

    @PostMapping("/{code}/game/start-ready")
    public RoomView startReady(@PathVariable("code") String code, HttpServletRequest req) {
        return gameService.startReady(actor(code, req), code);
    }

    @PostMapping("/{code}/game/fallback")
    public RoomView fallback(@PathVariable("code") String code, HttpServletRequest req) {
        return gameService.fallback(actor(code, req), code);
    }

    @PostMapping("/{code}/game/records")
    public ResponseEntity<RoomView> record(@PathVariable("code") String code, @RequestBody GameRequests.Record body,
                                           HttpServletRequest req) {
        GameService.ActionResult r = gameService.record(actor(code, req), code, body.elapsedMs());
        return ResponseEntity.status(HttpStatus.CREATED).body(r.room());
    }
}
