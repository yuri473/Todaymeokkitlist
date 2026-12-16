package com.todaymeokkit.api;

import com.todaymeokkit.account.AccountPrincipal;
import com.todaymeokkit.account.MyRoomsService;
import com.todaymeokkit.domain.Actor;
import com.todaymeokkit.service.CsvExportService;
import java.util.Locale;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * 내 기록의 방별 동작: 개인 CSV와 개인 숨김 (명세 §11.4). 숨김은 본인 목록·캘린더·개인 CSV에만 적용된다.
 * API 오류 처리(ApiExceptionHandler)를 받도록 api 패키지에 둔다.
 */
@RestController
@RequestMapping("/api/me/rooms/{code}")
public class MeApiController {
    private final MyRoomsService myRooms;
    private final CsvExportService csv;

    public MeApiController(MyRoomsService myRooms, CsvExportService csv) {
        this.myRooms = myRooms;
        this.csv = csv;
    }

    @GetMapping("/result.csv")
    public ResponseEntity<byte[]> download(@AuthenticationPrincipal AccountPrincipal user,
                                           @PathVariable("code") String code, Locale locale) {
        byte[] body = csv.historyCsv(Actor.user(user.getId()), code, locale);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header("Content-Disposition", "attachment; filename=menu-result-" + code + ".csv")
                .cacheControl(CacheControl.noStore()).body(body);
    }

    @PutMapping("/hidden")
    public ResponseEntity<Void> hide(@AuthenticationPrincipal AccountPrincipal user, @PathVariable("code") String code) {
        myRooms.setHidden(user.getId(), code, true);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/hidden")
    public ResponseEntity<Void> unhide(@AuthenticationPrincipal AccountPrincipal user, @PathVariable("code") String code) {
        myRooms.setHidden(user.getId(), code, false);
        return ResponseEntity.noContent().build();
    }
}
