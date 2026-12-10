package com.todaymeokkit.api;

import com.todaymeokkit.account.AccountPrincipal;
import com.todaymeokkit.account.GroupService;
import com.todaymeokkit.domain.Menu;
import com.todaymeokkit.domain.MenuKeys;
import com.todaymeokkit.repository.MenuRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** 메뉴 목록·모임 REST API (명세 §8). G = /api/groups/{id}. 모두 로그인 계정 전용. */
@RestController
public class GroupApiController {
    private final GroupService groups;
    private final MenuRepository menus;

    public GroupApiController(GroupService groups, MenuRepository menus) {
        this.groups = groups;
        this.menus = menus;
    }

    public record CreateRequest(String name) {}
    public record MenusRequest(List<String> menuIds) {}
    public record InviteResponse(String token, String path) {}
    public record AcceptRequest(String token) {}
    public record RecommendationRequest(String key, Integer position) {}
    public record CatalogItem(String id, String name, String nameEn, String category) {}

    @GetMapping("/api/groups")
    public List<GroupService.Summary> mine(@AuthenticationPrincipal AccountPrincipal user) {
        return groups.mine(user.getId());
    }

    @PostMapping("/api/groups")
    public ResponseEntity<GroupService.Summary> create(@AuthenticationPrincipal AccountPrincipal user,
                                                       @RequestBody CreateRequest body) {
        GroupService.Summary g = groups.create(user.getId(), body.name());
        return ResponseEntity.created(URI.create("/api/groups/" + g.id())).body(g);
    }

    @GetMapping("/api/groups/{id}")
    public GroupService.Detail detail(@AuthenticationPrincipal AccountPrincipal user, @PathVariable("id") String id) {
        return groups.detail(user.getId(), id);
    }

    @PutMapping("/api/groups/{id}/menus")
    public GroupService.Detail menus(@AuthenticationPrincipal AccountPrincipal user, @PathVariable("id") String id,
                                     @RequestBody MenusRequest body) {
        return groups.replaceMenus(user.getId(), id, body.menuIds());
    }

    @PostMapping("/api/groups/{id}/menu-imports")
    public GroupService.Detail importMenus(@AuthenticationPrincipal AccountPrincipal user, @PathVariable("id") String id,
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file) throws java.io.IOException {
        return groups.importMenus(user.getId(), id, file.getBytes());
    }

    @PostMapping("/api/groups/{id}/recommendations")
    public GroupService.Detail applyRecommendation(@AuthenticationPrincipal AccountPrincipal user,
                                                   @PathVariable("id") String id, @RequestBody RecommendationRequest body) {
        return groups.applyRecommendation(user.getId(), id, body.key(), body.position() == null ? 0 : body.position());
    }

    @PostMapping("/api/groups/{id}/invites")
    public ResponseEntity<InviteResponse> invite(@AuthenticationPrincipal AccountPrincipal user, @PathVariable("id") String id) {
        String token = groups.rotateInvite(user.getId(), id);
        return ResponseEntity.status(HttpStatus.CREATED).body(new InviteResponse(token, "/group-invites/" + token));
    }

    @PostMapping("/api/group-invites/accept")
    public ResponseEntity<Map<String, String>> accept(@AuthenticationPrincipal AccountPrincipal user,
                                                      @RequestBody AcceptRequest body) {
        GroupService.AcceptResult r = groups.accept(user.getId(), body.token());
        return ResponseEntity.status(r.created() ? HttpStatus.CREATED : HttpStatus.OK).body(Map.of("groupId", r.groupId()));
    }

    @DeleteMapping("/api/groups/{id}/members/{userId}")
    public ResponseEntity<Void> removeMember(@AuthenticationPrincipal AccountPrincipal user, @PathVariable("id") String id,
                                             @PathVariable("userId") String userId) {
        groups.removeMember(user.getId(), id, userId);
        return ResponseEntity.noContent().build();
    }

    /** 목록 편집용 카탈로그 검색 (20건). */
    @GetMapping("/api/menus")
    public List<CatalogItem> catalog(@RequestParam(name = "q", defaultValue = "") String q) {
        String key = MenuKeys.normalize(q);
        List<Menu> found = key.isEmpty()
                ? menus.findByDefaultPositionNotNullOrderByDefaultPosition()
                : menus.search(key.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"), PageRequest.of(0, 20));
        return found.stream().map(m -> new CatalogItem(m.getId().toString(), m.getName(), m.getNameEn(), m.getCategory().name())).toList();
    }
}
