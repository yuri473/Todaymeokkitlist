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
    private final CsvImportService csvImport;
    private final CsvExportService csvExport;
    private final RoomTimerService timers;
    private final ActorResolver actors;
    private final MessageSource messages;

    public RoomApiController(RoomService rooms, VotingService voting, GameService gameService,
                             CsvImportService csvImport, CsvExportService csvExport,
                             RoomTimerService timers, ActorResolver actors, MessageSource messages) {
        this.gameService = gameService;
        this.csvImport = csvImport;
        this.csvExport = csvExport;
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
                messages.getMessage("room.defaultTitle", null, locale), body.groupId());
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
        return rooms.updateSettings(actor(code, req), code, body.getTitle(), body.getGroupId(), body.groupIdPresent(),
                body.getStateVersion());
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

    // ------------------------------------------------------------ CSV (명세 §9)

    private static final java.util.Set<String> CSV_TYPES = java.util.Set.of(
            "text/csv", "text/plain", "application/csv", "application/vnd.ms-excel", "application/octet-stream");

    @PostMapping(value = "/{code}/menu-imports", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CsvImportService.ImportResult> importMenus(
            @PathVariable("code") String code,
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file,
            HttpServletRequest req) throws java.io.IOException {
        String filename = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase(Locale.ROOT);
        String type = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT).split(";")[0].strip();
        // 브라우저마다 .csv 의 MIME이 달라(윈도우는 vnd.ms-excel) 확장자와 MIME을 함께 본다
        if (!filename.endsWith(".csv") || !(type.isEmpty() || CSV_TYPES.contains(type))) {
            throw new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_FORMAT", ".csv 파일만 올릴 수 있어요.");
        }
        if (file.getSize() > CsvImportService.MAX_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "CSV 파일은 64KB 이하로 올려 주세요.");
        }
        CsvImportService.ImportResult r = csvImport.importCsv(actor(code, req), code, file.getBytes());
        return ResponseEntity.status(HttpStatus.CREATED).body(r);
    }

    @DeleteMapping("/{code}/menus/{menuId}")
    public ResponseEntity<Void> removeMenu(@PathVariable("code") String code, @PathVariable("menuId") String menuId,
                                           HttpServletRequest req) {
        csvImport.removeCsvMenu(actor(code, req), code, menuId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{code}/result.csv")
    public ResponseEntity<byte[]> resultCsv(@PathVariable("code") String code, HttpServletRequest req) {
        byte[] body = csvExport.resultCsv(actor(code, req), code);
        return ResponseEntity.ok()
                .contentType(org.springframework.http.MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(org.springframework.http.HttpHeaders.CONTENT_DISPOSITION,
                        org.springframework.http.ContentDisposition.attachment()
                                .filename("menu-result-" + code + ".csv").build().toString())
                .cacheControl(org.springframework.http.CacheControl.noStore())
                .body(body);
    }
}
