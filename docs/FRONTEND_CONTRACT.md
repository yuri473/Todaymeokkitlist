# FRONTEND_CONTRACT — 기존 서버 연동 계약

> **2026-12-10 인계 주의:** 이 문서는 기존 소스 기준선이다. 목표 업무 규칙은 DECISION_LOG §18, IMPROVEMENT_PLAN §8을 따른다. 의도적으로 변경할 계약은 이전→신규와 호출자·테스트를 기록하고, 유지 대상 보안/연동은 보존한다. 이 안내는 기존 API의 실제 변경을 뜻하지 않는다.


- 버전 0.1 / 2026-12-10. 대상: 오늘 뭐 빼? 기존 소스 ZIP SHA-256 `727c77765c9aae794b95e840d0c592634fba7d4dca1fe75ec506c90d8c020b42` (재계산 일치).
- 상태: 정적 계약 초안, 실제 HTTP/DB 시험 미수행. M5 승인 전 기존 정책 변경 금지. 원격 일치 미확인.
- 상위: 00_MASTER_GUIDE v1.2 M3/M5/M6, 00_DOCUMENT_SPEC v1.0, IMPLEMENTATION_MAP v0.3 이상, 소스 docs/MENU_BATTLE_SPEC.md v2.0 §8~9. 명세와 실제 구현 충돌 시 실제 동작을 검증하고 양쪽 기록. 아래는 소스의 직접 관찰과 별도 제안이다.
- 경로 표기 J=`app/src/main/java/com/todaymeokkit/`, S=`app/src/main/resources/static/js/`, R=`/api/rooms/{code}`, G=`/api/groups/{id}`. 경로 변수는 URL 인코딩하고 ID는 문자열 유지. 표의 응답은 선언 기준이며 필드별 값과 HTTP 실행 결과는 별도 시험 필요.

## FC01 공통 통신 및 신원

근거 S/api.js 1~34, J/config/SecurityConfig.java, J/api/ApiError.java 및 ApiExceptionHandler.java, J/web/ActorResolver.java. 기존 같은 origin의 Thymeleaf/HTML/JS 연동을 기본 검토안으로 두되 M6의 프론트 구조는 미결. 기존 api.js는 GET 외 요청에 meta `_csrf` 우선 또는 `XSRF-TOKEN` 쿠키를 읽어 `X-XSRF-TOKEN` 헤더로 전달; JSON은 Content-Type application/json, FormData는 브라우저가 boundary 지정하도록 직접 설정하지 않음. fetch credentials same-origin, cache no-store. 204는 null, 성공 `{data,rtt,receivedAt}`. 오류 JSON `{error:{code,message,fields,requestId,rows?}}`, rows는 `{row,message}` 배열. 현재 JS 래퍼는 status/code/rows를 Error에 보존하고 fields/requestId는 보존하지 않으므로 새 UI 인라인 오류용 확장 후보. 401/403/409 등을 동일하게 처리하지 말 것. 기존 방 화면은 401에 `/join/{code}` 이동, STATE_CHANGED/PHASE_CLOSED 안내 후 재조회, ROOM_CLOSED 타이머 정지. 새 UI에서 네트워크 오류·재시도·중복 요청·이탈을 검증. 쿠키/세션/CSRF 및 서버 권한을 대체하지 말 것. 직접 URL 접근 및 서버 요청도 테스트한다.

## FC02 회원 및 방 진입

근거 J/web/{AuthController,RoomPageController,HomeController,MeController}.java 및 J/api/RoomApiController.java, IMPLEMENTATION_MAP §7. MVC GET/POST `/signup`, POST `/login`, POST `/logout`, GET `/rooms/new`, POST `/rooms`, GET/POST `/join/{code}`, GET `/join?code=...`, GET `/rooms/{code}`, `/me/rooms`, `/me/lists` 기존 흐름 유지 후보. 회원가입 필드 username/displayName/password/passwordConfirm; 성공 /login, 오류 폼. 방 생성/입장 nickname 폼, 성공 방으로 redirect. 계정이면 표시명 사용 가능한 REST 경로. 기존 게스트 신원은 서버 발급, 로그인 병합 정책 유지.

| HTTP | 입력 | 응답 / 용도 |
|---|---|---|
| POST /api/rooms | nickname, groupId(선택) | 201 RoomView, Location |
| GET /api/rooms/active | 없음 | RoomSummary 배열 |
| POST R/participants | nickname | 신규 201, 재입장 200 RoomView |
| GET R | 없음 | RoomView |
| POST R/heartbeat | 없음 | 204 |
| POST R/host-claims | 없음 | RoomView |
| PUT R/settings | title, stateVersion 선택, groupId 선택 | RoomView. groupId 생략 유지, null 대표 목록 복귀 |
| POST R/start | stateVersion 선택 | RoomView |
| GET /api/me/rooms | 로그인 | History(active,past); active code/title/state/host, past code/title/closedAt/finalMenu/finalMenuEn/closeReason |

방 설정과 시작에 최신 stateVersion 전달. 방장 여부는 self.host, 인수 가능 여부 self.canClaimHost. 입장/최소·최대 인원/방장 여부/시작 후 가입은 서버 정책이 최종 판단. 화면에서 버튼을 숨기는 것만으로 인가 완료가 아니다.

## FC03 방 상태 응답과 폴링

근거 J/service/RoomView.java 전체 record, J/domain/RoomState.java, S/room.js 1~105, 670~735. RoomView 필드: code,title,state,stateVersion,serverTime,phaseId,phase,phaseDueAt,participantCount,submittedCount,hostOnline,closeReason,self,members,menus,candidateIds,mySuggestions,myBallot,decision,game,groupId. phase={id,kind,attempt}; self={participantId,nickname,host,submitted,canClaimHost}; members[]={id,nickname,joinOrder,host,online,submitted}; menus[]={id,name,nameEn,category,origin}; myBallot={menuIds,vetoes,menuId}; decision={menuId,name,nameEn,method}. null 허용 필드는 상태에 따라 방어적으로 처리. myBallot은 자기 표만, 다른 사람 표를 추측하거나 중간 공개하지 않는다.

| state | 사용자 할 일 / 표시 기준 |
|---|---|
| LOBBY | 참여자·초대·방장 설정/시작 |
| SUGGEST | 후보 선택, 제출 여부 |
| NO_SUGGESTIONS | 방장 재시작 또는 종료 |
| VETO | candidateIds 제외 선택 |
| CHOOSE | 방장 MAJORITY/GAME 선택 |
| MAJORITY | candidateIds 중 하나 |
| SUPPORT | game.mySupport, supporterCount, supportDeadline |
| LADDER_PICK | ladder.slots, 방장 slot 선택 |
| SKILL_READY | myReady, readyCount, 방장 진행/대체 |
| SKILL_PLAY | canPlay, startAt, playDeadline, hasRecord |
| GAME_REVEAL | reveal 기반 애니메이션 |
| CLOSED | 결과 조회 및 타이머 정지 |

기존 일반 폴링 3000ms, 게임 1000ms, heartbeat 15000ms, 시계 250ms. 서버 시각 추정 serverTime + RTT/2 + performance.now 경과. 탭 숨김 정지, 복귀 즉시 heartbeat/refresh. phaseId 변경 시 draft 초기화, 동일 단계에서는 선택 유지. 현재 JS polling/busy로 일부 요청 중첩 제한; 이미 진행 중인 조회가 쓰기 응답보다 늦게 도착할 가능성은 검증 후보(확정 결함 아님). 새 UI는 오래된 응답으로 최신 상태를 되돌리지 않도록 검증하고, 서버 상태에 없는 전이를 로컬에서 결정하지 말 것. 타이머는 서버 결정 보조 표시이며 실제 결정 권한 없음.

## FC04 투표 및 검색

근거 J/api/RoomApiController.java catalog/ballot/close/retry/end/method/result, J/service/{BallotInput,CatalogView,VotingService,ResultView}.java, J/domain/{MenuCategory,VetoReason}.java, S/room.js 300/321/402/442행. 카테고리 KOREAN/CHINESE/JAPANESE/WESTERN/OTHER. 제외 사유 PREFERENCE/CANNOT_EAT. 다음 JSON은 설명용 예시, ID는 실제 응답에서 취한다.

| HTTP | 입력 | 응답 |
|---|---|---|
| GET R/catalog?q=...&page=0 | q 선택, page 기본 0 | {items,page,hasNext,exactMatch}; item={roomMenuId,name,nameEn,category,inRoom} |
| POST R/phases/{phaseId}/ballots (SUGGEST) | {"menus":[{"menuId":"1"},{"customName":"부대찌개","category":"KOREAN"}]} | 신규 201/기존 200 RoomView |
| 동일 (VETO) | {"vetoes":[{"menuId":"1","reason":"CANNOT_EAT"}]} | 동일 |
| 동일 (MAJORITY) | {"menuId":"1"} | 동일 |
| POST R/phases/{phaseId}/close | {"confirm":true} | RoomView |
| POST R/suggestion-retries | 없음 | RoomView |
| POST R/end | 없음 | RoomView |
| POST R/method | {"method":"MAJORITY"} 또는 GAME | RoomView |
| GET R/result | 없음 | ResultView |

제안 0~3개; 검색 결과 inRoom=true는 roomMenuId 사용, false는 name/category 방식으로 제안. exactMatch면 기존 메뉴/별칭 우선. VETO 빈 배열 허용, MAJORITY 한 개. 현재 확정 후 변경 제출 거부. 조기 마감은 방장 및 현재 단계 등 서버 조건에 의존. 기존 정책 변경 후보(재제출/조기 마감/개인 선호)는 미승인. 서버에서 자동으로 다음 단계 전환될 수 있으므로 응답 state를 사용.

ResultView={state,closeReason,decision,suggest,veto,majority,game}; decision={menuId,name,nameEn,method,gameType}; suggest={submitted,members,candidates}; veto={submitted,members,survivors,excluded}; excluded 항목 {id,name,nameEn,reasons}, reasons 값 {count,nicknames}; majority={submitted,members,counts,winners}; game={type,via,supports,fiveOutcome,teams,ladderStart,ladderSlots}. Counted={id,name,nameEn,count}. 참여자 전용 상세 공개 유지. 모임 기록/CSV와 상세 결과를 혼동하지 않는다.

## FC05 게임

근거 J/api/dto/GameRequests.java, J/api/RoomApiController.java 게임 부분, J/service/{GameService,RoomView}.java, S/room.js 464~542. 모든 경로 R/game 하위.

| POST 경로 | JSON | 응답 |
|---|---|---|
| /support | {"menuId":"1"} | 201 또는 200 RoomView |
| /ladder-pick | {"slot":1} (1부터) | RoomView |
| /ready | 없음 | RoomView |
| /start-ready | 없음 | RoomView |
| /fallback | 없음 | RoomView |
| /records | {"elapsedMs":5010} | 201 RoomView |

Game={type,supportDeadline,supporterCount,mySupport,supports,ladder,readyCount,myReady,canPlay,hasRecord,playerCount,recordedCount,startAt,playDeadline,reveal}. ladder={slots,levels,bottoms,rungs,start,end}; reveal={via,winnerId,revealAt,wheel,five}; wheel 항목 {menuId,weight}; five={outcome,teams}; team={menuId,avgErrorMs,validCount,players}; player={nickname,errorMs}. 공개 시점: type/supports 응원 마감 뒤, 사다리 경로/도착 메뉴 선택 뒤, winner/reveal GAME_REVEAL부터. UI는 미공개 값에 접근한다고 가정하지 않고 결과를 자체 생성하지 않는다. 5초 목표 5000ms, MAX_ELAPSED_MS=10000 (GameService 상수); 제출 자격/범위/기한은 서버 확인. 독립 게임과 방 게임의 결과 결정 권한 구분. 동일 응원 즉시 종료, 사다리 권한 변경은 M5 승인 후보.

## FC06 모임 및 CSV

근거 J/api/GroupApiController.java 전체, J/account/GroupService.java record 선언/replaceMenus/applyRecommendation, S/group.js. 로그인 필수.

| HTTP | 입력 | 응답 |
|---|---|---|
| GET /api/groups | 없음 | Summary[] |
| POST /api/groups | {name} | 201 Summary |
| GET G | 없음 | Detail |
| PUT G/menus | {menuIds:[문자열 ID 20개]} | Detail |
| POST G/recommendations | {key,position:1~20} | Detail |
| POST G/invites | 없음 | 201 {token,path,expiresAt} (발급 후 24시간 유효, 재발급 시 이전 링크 무효) |
| POST /api/group-invites/accept | {token} | 201/200 {groupId}, 만료 410 INVITE_EXPIRED, 없음·교체 404 |
| DELETE G/members/{userId} | 없음 | 204 |
| GET /api/menus?q=... | q 기본 빈 값 | [{id,name,nameEn,category}] |

Summary={id,name,owner,memberCount}; Detail={id,name,owner,menus,members,history,recommendations}; menus 항목 {position,menuId,name,nameEn,category}; members {userId,displayName,owner,joinedAt}; history {closedAt,finalMenu,finalMenuEn,code,participated}; recommendations {key,name,nameEn,category,rooms}. 서버 소유자/멤버 검사 보존. 초대 회전 및 탈퇴 흐름은 실행 검증 필요.

CSV 근거 J/api/RoomApiController.java importMenus/removeMenu/resultCsv, J/service/{CsvImportService,CsvExportService}.java. POST R/menu-imports multipart/form-data의 file 필드, .csv 확장자/MIME 검사, 64KiB 이하, 최대 추가 36개, 입력 헤더 name,category (영문), category enum. 응답 201 {added:[{id,name,category}],csvTotal,room}. 업로드 행 오류는 error.rows. DELETE R/menus/{menuId} 204 후 GET R. GET R/result.csv는 JSON이 아니라 UTF-8 CSV 첨부, 이름 menu-result-{code}.csv, no-store. 현재 헤더 menu_name,survives,preference_veto_count,cannot_eat_count,final_choice; 결과/후보 파일 형식 다름. 방장 권한/시점/개인정보 제외/수식 방어 보존. 한국어 출력 요구는 기존 계약이 아닌 변경 후보.

## FC07 독립 게임·번역 및 재사용

근거 S/api.js, room.js, standalone.js, game-core.js; resources/static/games/standalone.html; J/web/JsMessages.java, J/config/WebConfig.java. 기존 API 래퍼·게임 시각화 공통 코어·번역 사전은 재사용 검토 후보, 기존 HTML/CSS 시안은 제약 아님. lang 변경·cookie/localStorage 동기화, 한국어/영어 메시지와 nameEn 없을 때 name 사용, 사용자 입력 원문 유지. 독립 게임은 서버 없이 게임 자체 실행 가능 여부를 M7에서 별도 검증. 현재 UI의 DOM ID 의존성 때문에 room.js 전체를 새 화면에 그대로 연결한다고 가정하지 않는다. Builder는 별도 CLI로 UI 직접 연동 대상 아님.

## FC08 검수 및 변경 승인

M5에서 UX 변경 후보 승인 후 현재 계약/변경 계약을 별도 구분하고 M6에서 구현. 최소 시험: 게스트→방 생성→다른 브라우저 입장→전 단계/동점/0개/1개→결과, 잘못된 ID/중복/늦은 제출, 동시 제출, 방장 아닌 요청, CSRF, 로그인 병합, 새로고침/탭 복귀/오래된 응답, CSV 행 오류와 다운로드, 모임 권한, 언어, 독립 게임. 응답 상태·본문·DB·화면을 대조하고 TEST_EVIDENCE에 환경/입력/기대/실제 기록. 현재 모든 실행 결과 미확인. 소스 직접 열어 컨트롤러/record/JS 주요 호출/enum/CSV 헤더 대조; 전체 서비스 분기와 권한 조건, nullable 및 DTO 필드별 실제 HTTP 직렬화는 미완료. 별도 재현 시험 미수행. AI 사용 기록 및 기존 소스 변경 없음.

| 버전 | 날짜 | 변경 |
|---|---|---|
| 0.1 | 2026-12-10 | 기존 API/응답/상태/동기화/오류/재사용 계약 초안 작성 |

### 2026-12-10 구현 변경 계약 (WORK_START 우선)
- 기존 방 URL과 CSRF, 폴링/heartbeat, 문자열 ID는 유지. 마감 전 같은 phaseId에서 다른 표는 현재 자리 표 갱신(200), 마감 후 409.
- VETO는 PREFERENCE / CANNOT_EAT 분리, 자기 제안 제외 서버 거절, 절대 제외 우선 및 최고점 유효(0 포함). CHOOSE 후보는 공동 최고만; method MAJORITY 1회, GAME=서버 균등 룰렛, END=공동 종료. RoomView.runoffDone.
- FAILED에서 method RECOMMEND 또는 END. REASONS 표: positiveTags/negativeTags 배열, 서버가 본인 reasonQuestions에서 허용한 태그만. RECOMMEND 표: recommendationIds 배열(0~9, 후보 내 중복 없이). 결과 recommendation 집계/공동 winners. 개인 특징 응답은 타인에게 미공개.
- RoomView.pastExcludedIds는 로그인한 본인 최근 종료방의 절대 제외 메뉴와 현재 방 메뉴의 교집합만. 세션 저장소의 해제는 서버 표에 포함되지 않음.
- GET/POST /me/rooms/{code}/save: 로그인한 종료방 방장만 새 모임 생성·연결. GET /api/me/rooms/{code}/result.csv: 로그인한 당시 참가자 자신의 기록 집계. 기존 /api/rooms/{code}/result.csv 경로와 방장 권한 보존. POST /api/groups/{id}/menu-imports: 소유자의 카탈로그 20개 CSV 교체, 전체 검증 후 트랜잭션 저장.
- V3 migration: room_phase.kind 열에 REASONS, RECOMMEND 추가. V1/V2 불변.
- 위 계약은 정적 구현 및 단위 테스트가 확인된 범위. 새 MySQL/브라우저 실측은 아직 미확인.
