# UX 라이팅 변경 전후 (V4 §9)

통합 기준(`integration/ux-v4-base`) 대비 `fix/ux-v4`에서 바꾼 문구 전체입니다. 키·치환 변수는 그대로 두었고, 새 키는 변경 전이 `—`입니다. 배틀 전용 문구는 대상이 아닙니다.

서버 오류 문구(`server:`)는 Java 코드의 한국어와 `i18n/server-en.tsv` 영어를 함께 바꿨습니다.

| 키 | 변경 전 (ko) | 변경 후 (ko) | 변경 전 (en) | 변경 후 (en) |
|---|---|---|---|---|
| `auth.displayName` | 표시 이름 | 닉네임 | Display name | Nickname |
| `auth.displayName.hint` | 2–20자. 방에 들어갈 때 기본 닉네임으로 써요. | 2–20자. 방에서 친구들에게 보이는 이름이에요. | 2–20 characters. Used as your default nickname. | 2–20 characters. This is the name friends see in rooms. |
| `auth.username.hint` | 영문 소문자·숫자·밑줄 4–24자 | 영문 소문자·숫자·_ 4–24자 | 4–24 lowercase letters, digits, or underscores | 4–24 lowercase letters, digits, or _ |
| `auth.login.lead` | 로그인하면 이 브라우저에서 만들고 참여한 방이 계정으로 자동 저장돼요. 다른 기기에서도 이어서 할 수 있어요. | 로그인하면 이 브라우저에서 참여한 방도 내 기록에 모여요. | Log in to save rooms you created or joined in this browser to your account, and continue on other devices. | Log in and rooms you joined in this browser move to your history. |
| `auth.signup.lead` | 게스트로도 방을 만들고 투표할 수 있어요. 계정은 기록을 모아 보고 다른 기기에서 이어갈 때 필요해요. | 가입하지 않아도 방을 만들 수 있어요. 계정이 있으면 기록을 모아 보고 모임을 만들 수 있어요. | You can create rooms and vote as a guest. An account lets you keep your history and continue on other devices. | You can make rooms without an account. With one, you can keep your history and make groups. |
| `signup.error.displayName` | 표시 이름은 2–20자로 입력해 주세요. | 닉네임은 2–20자로 입력해 주세요. | Display name must be 2–20 characters. | Nickname must be 2–20 characters. |
| `auth.pw.show` | — | 비밀번호 보기 | — | Show password |
| `auth.pw.hide` | — | 비밀번호 숨기기 | — | Hide password |
| `auth.pw.showConfirm` | — | 비밀번호 확인 보기 | — | Show confirmed password |
| `auth.pw.hideConfirm` | — | 비밀번호 확인 숨기기 | — | Hide confirmed password |
| `auth.pw.match` | — | 비밀번호가 같아요. | — | Passwords match. |
| `auth.pw.mismatch` | — | 위 비밀번호와 아직 달라요. | — | Doesn't match the password above yet. |
| `profile.nickname.edit` | — | 닉네임 바꾸기 | — | Change nickname |
| `profile.nickname.hint` | 2–20자. 새로 만들거나 들어가는 방부터 이 이름이 쓰여요. | 2–20자. 다음에 만들거나 들어가는 방부터 이 이름이 보여요. | 2–20 characters. Used from the next room you create or join. | 2–20 characters. Shown from the next room you make or join. |
| `profile.guest.lead` | 로그인하면 내 기록과 모임을 쓸 수 있어요. | 로그인하면 내 기록과 모임을 쓸 수 있어요. | Log in to use your history and groups. | Log in to see your history and groups. |
| `js.history.moreFor` | — | {name} 기록 더보기 | — | More for {name} |
| `js.history.hide` | 숨기기 | 내 기록에서 숨기기 | Hide | Hide from my history |
| `js.history.hideHint` | — | 방 기록은 지워지지 않아요 | — | The room's record isn't deleted |
| `js.history.hideConfirm` | 내 기록에서 숨길까요? 다른 참가자와 모임의 기록은 그대로예요. | 이 기록을 내 기록에서 숨길까요? 다른 참가자와 모임의 기록은 그대로예요. | Hide this from your history? Other people's and the group's records stay as they are. | Hide this from your history? Other people's and the group's records stay as they are. |
| `js.csv.download` | 결과 CSV 다운로드 | 결과 CSV 받기 | Download result CSV | Download result CSV |
| `js.history.empty` | 아직 끝난 기록이 없어요. | 아직 함께 고른 메뉴가 없어요. | No finished decisions yet. | No menus picked together yet. |
| `js.history.search` | 음식 이름 검색 | 음식 이름으로 찾기 | Search by food | Search by food name |
| `group.lists.title` | 내 메뉴 목록 | 모임 | My menu lists | Groups |
| `group.lists.emptyTitle` | — | 아직 모임이 없어요 | — | No groups yet |
| `group.lists.empty` | 아직 만든 목록이 없어요. | 자주 만나는 친구들과 모임을 만들면 함께 고른 메뉴가 여기 쌓여요. | No lists yet. | Make a group with friends you eat with often. The menus you pick together build up here. |
| `group.lists.members` | 멤버 {0}명 | 멤버 {0}명 | {0} member(s) | {0} members |
| `group.create.name` | 새 목록 이름 | 모임 이름 | New list name | Group name |
| `group.create.placeholder` | 예: 동아리용, 가족용 | 예: 컴공과, 우리 가족 | e.g. Club, Family | e.g. CS class, Family |
| `group.create.submit` | 목록 만들기 | 모임 만들기 | Create list | Make a group |
| `group.create.go` | — | 만들기 | — | Make |
| `js.group.more` | — | 모임 더보기 | — | More group options |
| `js.group.backToGroup` | — | 모임으로 돌아가기 | — | Back to group |
| `js.group.memberCount` | — | 멤버 {n}명 | — | {n} members |
| `js.group.membersTitle` | — | 멤버 {n}명 | — | {n} members |
| `js.group.membersRow` | — | 멤버 보기 | — | Members |
| `js.group.inviteTitle` | — | 친구 초대 | — | Invite friends |
| `js.group.inviteLead` | — | 링크를 받은 친구가 로그인하면 바로 이 모임에 들어와요. | — | Friends who open the link and log in join this group right away. |
| `js.group.inviteCopy` | — | 초대 링크 복사 | — | Copy invite link |
| `js.group.inviteValid` | — | 링크는 만든 뒤 24시간 동안 쓸 수 있어요. | — | The link works for 24 hours after it's made. |
| `js.group.inviteCopied` | — | 초대 링크를 복사했어요. | — | Invite link copied. |
| `js.group.inviteCopiedNew` | — | 전 링크가 만료돼서 새 링크를 복사했어요. | — | The old link expired, so a new one was copied. |
| `js.group.inviteCopyManual` | — | 복사하지 못했어요. 위 링크를 길게 눌러 직접 복사해 주세요. | — | Couldn't copy. Press and hold the link above to copy it. |
| `js.group.ctaTitle` | — | 오늘 뭐 먹을까? | — | What should we eat today? |
| `js.group.ctaLead` | — | 친구들과 메뉴를 정해요. | — | Decide on a menu with friends. |
| `js.group.ctaGo` | — | 메뉴 결정 시작 | — | Start deciding |
| `js.group.roomTitle` | — | {name} 메뉴 고르기 | — | {name} menu pick |
| `js.group.past` | 지난 결정 | 함께한 메뉴 | Past decisions | Menus we picked |
| `js.group.pastOf` | — | {name} · 함께한 메뉴 | — | {name} · Menus we picked |
| `js.group.pastEmpty` | — | 아직 함께 고른 메뉴가 없어요. | — | No menus picked together yet. |
| `js.group.seeAll` | — | 전체 보기 ({n}) | — | See all ({n}) |
| `js.group.calendar` | — | 캘린더로 보기 | — | View calendar |
| `js.group.menusManage` | — | 모임 메뉴 관리 | — | Group menu |
| `js.group.menusLead` | — | 메뉴를 정할 때는 전체 메뉴에 더해 이 20개가 [모임 메뉴] 탭으로 보여요. 꼭 바꾸지 않아도 돼요. | — | When deciding, these 20 appear as a Group menu tab on top of all menus. You don't have to change them. |
| `js.group.menusLeadMember` | — | 메뉴를 정할 때 [모임 메뉴] 탭으로 보여요. 모임장이 바꿀 수 있어요. | — | Shown as the Group menu tab when deciding. The group owner can change them. |
| `js.group.owner` | 소유자 | 모임장 | Owner | Owner |
| `js.group.leave` | 모임 나가기 | 모임 나가기 | Leave | Leave group |
| `js.group.leaveConfirm` | 이 모임에서 나갈까요? 목록과 공동 기록을 더 볼 수 없어요. 직접 참여한 방은 내 기록에 남아요. | 이 모임에서 나갈까요? 모임의 메뉴와 함께한 기록을 더 볼 수 없어요. 직접 참여한 방은 내 기록에 남아요. | Leave this list? You'll lose access to the list and shared history. Rooms you joined stay in your history. | Leave this group? You won't see its menu or shared records anymore. Rooms you joined stay in your history. |
| `js.csv.title` | CSV로 후보 추가 | CSV로 메뉴 추가 | Add candidates from CSV | Add menus from CSV |
| `js.csv.file` | CSV 파일 선택 | CSV 파일 고르기 | Choose CSV file | Choose CSV file |
| `js.csv.noFile` | — | 고른 파일이 없어요 | — | No file chosen |
| `js.csv.help` | — | 파일 형식 안내 | — | File format |
| `js.csv.hint` | 헤더 name,category · UTF-8 · 64KB 이하 · 누적 36개까지. 분류: KOREAN, CHINESE, JAPANESE, WESTERN, OTHER | 첫 줄은 name,category 로 쓰고 UTF-8로 저장해 주세요. 파일은 64KB까지, 방에 올린 메뉴는 모두 합쳐 36개까지예요. 분류는 KOREAN, CHINESE, JAPANESE, WESTERN, OTHER 중 하나예요. | Header name,category · UTF-8 · up to 64KB · 36 in total. Categories: KOREAN, CHINESE, JAPANESE, WESTERN, OTHER | Start with a name,category header and save as UTF-8. Up to 64KB per file and 36 menus per room in total. Category is one of KOREAN, CHINESE, JAPANESE, WESTERN, OTHER. |
| `js.group.csv` | CSV로 목록 교체 | CSV로 20개 한 번에 바꾸기 | Replace list with CSV | Replace all 20 from CSV |
| `js.group.csvUpload` | — | 올려서 바꾸기 | — | Upload and replace |
| `js.group.csvHint` | 기존 카탈로그의 메뉴 20개와 분류를 입력하세요. | 카탈로그에 있는 메뉴 20개를 name,category 형식으로 적어 주세요. 하나라도 틀리면 아무것도 바꾸지 않아요. | Enter 20 catalog menus and categories. | List 20 catalog menus as name,category. If any row is wrong, nothing changes. |
| `js.group.csvSample` | 20개 샘플 다운로드 | 20개 샘플 받기 | Download 20-item sample | Download 20-menu sample |
| `js.suggest.none` | 추천 없음으로 확정 | 선택 없이 완료 | Submit with no picks | Done without picks |
| `js.dislike.none` | 다음 | 선택 없이 완료 | Next | Done without picks |
| `js.dislike.go` | — | 다음 | — | Next |
| `js.exclude.doneNone` | 선택 완료 | 선택 없이 완료 | Done | Done without picks |
| `js.suggest.done` | 고르기 완료 | 선택 완료 | Done | Done |
| `server:GroupService.java` | 목록 이름은 1–40자로 입력해 주세요. | 모임 이름은 1–40자로 입력해 주세요. | List names must be 1–40 characters. | Group names must be 1–40 characters. |
| `server:GroupService.java` | 목록 소유자만 할 수 있어요. | 모임장만 할 수 있어요. | Only the list owner can do this. | Only the group owner can do this. |
| `server:GroupService.java` | 이 메뉴 목록의 멤버만 쓸 수 있어요. | 이 모임의 멤버만 쓸 수 있어요. | Only members of this list can use it. | Only members of this group can use it. |
| `server:GroupService.java` | 메뉴 목록을 찾을 수 없어요. | 모임을 찾을 수 없어요. | Menu list not found. | Group not found. |
| `server:RoomService.java` | 잘못된 목록 ID예요. | 잘못된 모임 ID예요. | Invalid list ID. | Invalid group ID. |
| `home.headline` | 뭐 먹을지 모르겠으면\n싫은 것부터 빼 봐요 | 오늘 뭐 먹지?\n싫은 것부터 빼자! | Not sure what to eat?\nStart by ruling things out | What should we eat?\nRule things out first! |
| `home.lead` | 친구들이 고른 메뉴에서 못 먹는 건 빼고, 남은 걸로 같이 정해요. | 각자 먹고 싶은 메뉴를 고르고, 못 먹는 건 빼서 다 같이 정해요. | Take what your friends suggest, drop what someone can't eat, and decide on the rest together. | Everyone picks what they'd like, drops what they can't eat, and you decide together. |
| `home.newTitle` | 새 모임 시작하기 | 메뉴 정하러 가기 | Start a new meetup | Start deciding |
| `home.newHint` | 방을 만들고 친구에게 링크를 보내세요. | 방을 만들고 친구에게 링크를 보내요. | Create a room and share its link with friends. | Create a room and send the link to friends. |
| `home.step2` | 02 불호 제외 | 02 싫은 메뉴 빼기 | 02 Exclude | 02 Rule out |
| `js.lobby.title` | 친구를 불러 주세요 | 친구를 초대해요 | Invite your friends | Invite your friends |
| `js.people.title` | 들어온 사람 | 참여 중인 사람 | People here | In this room |
| `js.closeEarly` | 현재 인원으로 진행하기 | 지금 마감하기 | Continue with who's done | Close now |
| `js.closeEarly.lead` | 지금 진행하면 제출한 사람의 의견만 반영돼요. | 지금 마감하면 제출한 사람의 의견만 반영되고, 아직 고르지 않은 사람의 의견은 빠져요. | If you continue now, only submitted picks count. | If you close now, only submitted picks count. Anyone who hasn't chosen yet is left out. |
| `js.closeEarly.go` | 지금 진행하기 | 지금 마감하기 | Continue now | Close now |
| `js.tie.title` | 최고 점수 메뉴가 {n}개예요 | {n}개 메뉴가 공동 1위예요 | {n} menus share the top score | {n} menus are tied for first |
| `js.tie.lead` | 어떻게 정할지 모두 함께 골라 주세요. | 어떤 방법으로 정할까요? | Everyone, choose how to settle it. | How should we settle it? |
| `js.tie.method.END` | 이대로 마치기 | 공동 1위로 기록하고 마치기 | End here | Record the tie and finish |
| `js.tally.members` | 함께 정한 사람 | 참여 인원 | Decided by | People |
| `group.notFound` | 메뉴 목록을 찾을 수 없거나 멤버가 아니에요. | 모임을 찾을 수 없거나 멤버가 아니에요. | List not found, or you're not a member. | Group not found, or you're not a member. |
| `group.notFound.title` | 메뉴 목록을 볼 수 없어요 | 모임을 볼 수 없어요 | Can't open this list | Can't open this group |
| `group.invite.title` | 메뉴 목록 초대 | 모임 초대 | Menu list invite | Group invite |
| `group.invite.lead` | {1}님이 「{0}」 목록에 초대했어요. (멤버 {2}명) | {1}님이 「{0}」 모임에 초대했어요. (멤버 {2}명) | {1} invited you to "{0}". ({2} member(s)) | {1} invited you to "{0}". ({2} member(s)) |
| `group.invite.what` | 가입하면 이 목록으로 새 방을 만들고, 날짜별 최종 메뉴를 볼 수 있어요. 방의 투표 상세는 그 방 참여자만 볼 수 있어요. | 가입하면 이 모임으로 메뉴를 정하고, 함께 고른 메뉴를 날짜별로 볼 수 있어요. 투표 내용은 그 방에 참여한 사람만 볼 수 있어요. | Members can start rooms with this list and see final menus by date. Voting details are visible only to people in each room. | Members can decide menus with this group and see what you picked together by date. Voting details are visible only to people in each room. |
| `js.group.newRoom` | 이 목록으로 새 방 만들기 | 이 모임으로 메뉴 정하기 | New room with this list | Decide with this group |
| `js.group.replaced` | 목록을 바꿨어요. | 모임 메뉴를 바꿨어요. | List updated. | Group menus updated. |
| `js.room.group` | 메뉴 목록 | 모임 | Menu list | Group |
| `js.group.csvConfirm` | 현재 20개 목록을 CSV로 교체할까요? | 모임 메뉴 20개를 CSV 내용으로 바꿀까요? | Replace all 20 menu items? | Replace all 20 group menus with the CSV? |
| `js.group.csvDone` | CSV로 20개 목록을 바꿨어요. | CSV로 모임 메뉴 20개를 바꿨어요. | The 20-menu list was replaced from the CSV. | The 20 group menus were replaced from the CSV. |
| `js.group.csvRejected` | {n}줄을 읽지 못해서 목록을 바꾸지 않았어요. 고친 뒤 다시 올려 주세요. | {n}줄을 읽지 못해서 모임 메뉴를 바꾸지 않았어요. 고친 뒤 다시 올려 주세요. | {n} rows couldn't be read, so the list wasn't changed. Fix them and upload again. | {n} rows couldn't be read, so the group menus weren't changed. Fix them and upload again. |
| `me.lists` | 내 메뉴 목록 | 모임 | My menu lists | Groups |
| `js.tie.methodHint.END` | 공동 후보를 함께 기록하고 마쳐요 | 하나로 정하지 않고 공동 1위 메뉴를 모두 결과로 남겨요 | Record them together as a tie and finish | Keep all the tied menus as the result instead of picking one |
| `js.tie.rule` | 60초 뒤 또는 모두 고르면 마감돼요. 표가 같으면 다시 투표 → 랜덤 → 마치기 순으로 정해요. | 60초가 지나거나 모두 고르면 마감돼요. 표가 같으면 다시 투표 → 랜덤 → 기록하고 마치기 순으로 정해요. | Closes after 60 seconds or when everyone has voted. On a tie: revote, then random, then end. | Voting closes after 60 seconds or once everyone chooses. If votes are tied, it's settled in this order: vote again → random → record the tie. |
| `group.inviteInvalid` | 초대 링크가 올바르지 않거나 새로 바뀌었어요. 목록 소유자에게 새 링크를 받아 주세요. | 초대 링크가 올바르지 않거나 새 링크로 바뀌었어요. 모임장에게 새 링크를 받아 주세요. | This invite link is invalid or was replaced. Ask the owner for a new link. | This invite link is invalid or was replaced. Ask the group owner for a new one. |
| `group.inviteExpired.title` | — | 초대 링크가 만료됐어요 | — | This invite link has expired |
| `group.inviteExpired` | — | 초대 링크가 만료됐어요. 링크는 만든 뒤 24시간 동안만 쓸 수 있어요. 모임장에게 새 링크를 받아 주세요. | — | This invite link has expired. Links work for 24 hours after they're made. Ask the group owner for a new one. |

총 107개 항목.

## 문구 외 변경

- 대기실의 '더 올 친구가 있으면 기다려도 돼요' 줄은 바로 위 초대 안내와 겹쳐서 화면에서 뺐습니다 (키 `js.people.more`는 남겨 둠).
- 0개 선택이 허용되는 단계(메뉴 고르기·빼고 싶은 메뉴·꼭 뺄 메뉴)는 아무것도 안 골랐을 때 '선택 없이 완료', 고르면 '선택 완료'(빼고 싶은 메뉴는 다음 단계가 있으므로 '다음')로 바뀝니다. 제출 동작은 그대로입니다.
- 메뉴 이름(예: 마라샹궈)의 영어 이름은 B 담당 카탈로그 데이터라 수정하지 않았습니다.
