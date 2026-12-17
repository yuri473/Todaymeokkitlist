package com.todaymeokkit.api;

import com.todaymeokkit.account.AccountPrincipal;
import com.todaymeokkit.account.GroupService;
import com.todaymeokkit.domain.Menu;
import com.todaymeokkit.domain.MenuKeys;
import com.todaymeokkit.repository.MenuRepository;
import com.todaymeokkit.service.MenuCatalog;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** 메뉴 목록·모임 REST API (명세 §8). G = /api/groups/{id}. 모두 로그인 계정 전용. */
@RestController
public class GroupApiController {
    private static final int SEARCH_LIMIT = 20;
    /** DB에 아직 없는 카탈로그 메뉴를 건너뛰어도 20건을 채울 수 있게 넉넉히 찾는다. */
    private static final int SEARCH_SCAN = 50;

    private final GroupService groups;
    private final MenuRepository menus;
    private final MenuCatalog menuCatalog;

    public GroupApiController(GroupService groups, MenuRepository menus, MenuCatalog menuCatalog) {
        this.groups = groups;
        this.menus = menus;
        this.menuCatalog = menuCatalog;
    }

    public record CreateRequest(String name) {}
    public record MenusRequest(List<String> menuIds) {}
    public record InviteResponse(String token, String path, java.time.Instant expiresAt) {}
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
        GroupService.IssuedInvite inv = groups.rotateInvite(user.getId(), id);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new InviteResponse(inv.token(), "/group-invites/" + inv.token(), inv.expiresAt()));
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

    /**
     * 목록 편집용 카탈로그 검색 (20건). 검색어가 없으면 대표 메뉴.
     * 모임 목록은 menu 행을 가리키므로, 카탈로그에 있어도 아직 DB에 반영되지 않은 메뉴는 고를 수 없어 뺀다.
     */
    @GetMapping("/api/menus")
    public List<CatalogItem> catalog(@RequestParam(name = "q", defaultValue = "") String q) {
        List<CatalogItem> out = new ArrayList<>();
        if (MenuKeys.normalize(q).isEmpty()) {
            for (Menu m : menus.findByDefaultPositionNotNullOrderByDefaultPosition()) {
                out.add(new CatalogItem(m.getId().toString(), m.getName(), m.getNameEn(), m.getCategory().name()));
            }
            return out;
        }
        for (MenuCatalog.Found f : menuCatalog.search(q, SEARCH_SCAN)) {
            if (f.menuId() == null) continue;
            out.add(new CatalogItem(f.menuId().toString(), f.name(), f.nameEn(), f.category().name()));
            if (out.size() == SEARCH_LIMIT) break;
        }
        return out;
    }
}
