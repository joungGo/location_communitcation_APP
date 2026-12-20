# LoComm 디자인 (5단계 핸드오프)

로콤 첫 버전 화면은 4단계 프로토타입을 기준으로 만든다. 색·글자·간격은 LoComm 디자인 시스템 토큰만 쓴다.

## 원본 위치

| 무엇 | 어디 |
| --- | --- |
| 디자인 시스템 (LoComm, 원티드 키트 기반, Pretendard) | https://claude.ai/artifact/LacDEjfdPQHKqVQ9Nq3gbD |
| 4단계 프로토타입 (화면 38개, 눌러 볼 수 있음) | https://claude.ai/artifact/25Aj7yd1EF3v7U14rtSuBV |
| 첫 버전 기획서 (기능 F1~F18, 화면 S01~S17) | https://claude.ai/artifact/UPcyejb3DdiRZS743SQMbq |

링크는 저장소 주인 계정에서만 열린다. 그래서 개발에 필요한 것은 아래처럼 저장소에도 복사해 두었다.

## 저장소 안 파일

| 경로 | 내용 |
| --- | --- |
| `design/tokens/tokens.json`, `tokens.css` | 디자인 시스템 토큰 원본 (2026-12-20 스냅샷) |
| `design/prototype/*.dc.html`, `canvas.json` | 프로토타입 화면 소스. 화면별 문구, 상태, 동작을 확인할 때 읽는다 (브라우저에서 바로 열리지는 않음) |
| `design/licenses/Pretendard-OFL.txt` | Pretendard 글꼴 라이선스 (SIL OFL 1.1). 앱 오픈소스 라이선스 화면에 함께 표기 |
| `android/app/src/main/java/com/locomm/app/designsystem/` | Compose 토큰: `LoCommColors`(시맨틱 색, 라이트·다크), `LoCommTypography`(19개 스타일), `LoCommDimens`(간격·반경·크기·elevation), `LoCommTheme` |
| `android/app/src/main/res/font/pretendard_*.otf` | Regular, Medium, SemiBold, Bold |

`LoCommColors.kt`, `LoCommTypography.kt`, `LoCommDimens.kt` 는 `tokens.json` 에서 생성된 파일이다. 손으로 고치지 않는다. 바뀌면 디자인 시스템에서 다시 받아 패키지 줄을 `com.locomm.app.designsystem` 으로 바꾸고, `LoCommTypography.kt` 에 `import com.locomm.app.R` 한 줄을 넣는다. 이 세 파일은 포맷 검사(spotless)에서 뺐다.

## Compose 규칙

- 화면은 `LoCommTheme { }` 안에서 그린다. 색은 `LoCommTheme.colors.foregroundNeutralPrimary` 처럼 시맨틱 이름으로만 읽고 `LoCommPalette` 를 직접 쓰지 않는다.
- 글자는 `LoCommTheme.typography.body1Normal` 등. 굵기 변형은 `.copy(fontWeight = …)`.
- `space-*`, `size-*`, `radius-*` 숫자는 그대로 dp, 글자는 sp, 자간은 em.
- 웹 그림자 `shadow-*` 대신 `LoCommElevation`(1·3·6·12dp).
- 눌림 효과 알파 12%(`LoCommInteraction.Pressed`), 비활성 43%, 터치 영역 48dp 이상, 포커스 테두리 2dp `foregroundBrandPrimary`.
- 고정 높이 대신 `heightIn(min = …)`. 글자 크기를 키운 사용자도 고려한다.
- 엣지 투 엣지로 그리고 상태 바·내비게이션 바는 `WindowInsets` 로 비운다.

## 컴포넌트 대응

프로토타입은 웹 컴포넌트 `window.LoComm.*` 로 만들었다. Compose 에서는 같은 이름으로 `designsystem/component/` 에 만든다 (7단계).

| 프로토타입 | Compose 에서 만들 것 | 비고 |
| --- | --- | --- |
| Button, TextButton, IconButton | `LoCommButton`, `LoCommTextButton`, `LoCommIconButton` | solid / outlined, primary / assistive, 크기 4단계 |
| TextField | `LoCommTextField` | 도움말·오류 문구, 글자 수 |
| Checkbox, Radio, Switch | `LoCommCheckbox`, `LoCommRadio`, `LoCommSwitch` | |
| Chip, SegmentedControl, Tab | `LoCommChip`, `LoCommSegmentedControl`, `LoCommTab` | 목록/라운지/스친 사람 전환은 SegmentedControl |
| ContentBadge, PushBadge | `LoCommBadge`, `LoCommPushBadge` | |
| ListCell, Divider | `LoCommListCell`, `LoCommDivider` | |
| BottomNavigation | `LoCommBottomBar` | 탭 3개: 주변, 대화, 내 정보 |
| Dialog, Toast, Snackbar | `LoCommDialog`, `LoCommToast`, `LoCommSnackbar` | 토스트 흐림은 API 31+ |
| Skeleton, Spinner | `LoCommSkeleton`, `LoCommSpinner` | |
| Icon (60개) | `LoCommIcons` (벡터 드로어블) | 디자인 시스템 아이콘 세트에서 옮김 |

## 화면 목록

화면 ID 는 기획서와 같다. 파일 이름은 `design/prototype/` 의 파일이다.

| ID | 화면 | 프로토타입 파일 | 상태 변형 |
| --- | --- | --- | --- |
| S01 | 익명 규칙 안내 | `Main.dc.html` | |
| S02 | 로그인 (카카오) | `S02-login.dc.html` | |
| S03 | 본인인증·약관 (PASS) | `S03-age-terms.dc.html` | `S03-minor` 만 19세 미만 |
| S04 | 프로필 만들기 | `S04-profile.dc.html` | |
| S05 | 권한 안내 | `S05-permission.dc.html` | `S05-denied` 권한 거절 |
| S06 | 홈: 감지 꺼짐 | `S06-home-off.dc.html` | `S06-code` 모임 코드 시트 |
| S07 | 홈: 감지 중 (목록) | `S07-home-on.dc.html` | `S07-hidden` 5명 미만, `S07-zero`, `S07-nobody`, `S07-searching` |
| S07 | 라운지 보기 + 호감 흐름 | `S07-lounge.dc.html` | `S07-lounge-few` 10명 미만 |
| S07 | 오늘 스친 사람 | `S07-passed.dc.html` | `S07-passed-off` 감지 꺼짐(S06)에서 열기 |
| S08 | 프로필 시트 | `S08-profile-sheet.dc.html` | `S08-sent`, `S08-limit`, `S08-passed` 떠난 사람에게 보내기, `S08-away` 스친 지 24시간 지남 |
| S09 | 호감 보내기 시트 | `S09-like-sheet.dc.html` | |
| S10 | 매칭 | `S10-match.dc.html` | |
| S11 | 대화 목록 | `S11-chats.dc.html` | `S11-empty` |
| S12 | 채팅방 | `S12-chat.dc.html` | `S12-chat-active`, `S12-chat-closed` |
| S13 | 보낸 호감 | `S13-sent.dc.html` | |
| S14 | 신고하기 | `S14-report.dc.html` | |
| S15 | 차단 | S08·S12 메뉴의 다이얼로그 | 목록은 `S16-blocked` |
| S16 | 내 정보 | `S16-me.dc.html` | `S16-blocked`, `S16-feedback` |
| S17 | 받은 호감함 | `S17-inbox.dc.html` | `S17-empty` |
| F17 | 2주 뒤 종료 질문 | `F17-survey.dc.html` | |
| - | 이용 정지 안내 | `X-suspended.dc.html` | |
| - | 시스템 알림 6종 | `H3-push.dc.html` | |
| A01~A05 | 관리자 웹 | `A-admin.dc.html` | 1280×900, 사이드바 전환 |

## 꼭 지킬 결정

- **익명:** 주변 목록과 라운지에는 사진, 닉네임, 성별만 보인다. 실명은 1:1 채팅에서 본인이 '실명 공개'를 고를 때만, 가입 때 본인인증한 이름이 그대로 간다. 사용자가 직접 입력하지 않는다.
- **위치:** 다른 사람의 실제 위치, 거리, 방향, 신호 세기는 어떤 화면에도 보여 주지 않는다. 본인이 허락해도 마찬가지다 (2026-12-20 결정).
- **라운지 보기:** 공간을 라운지 그림으로 그리고 감지된 사람을 테이블·소파에 무작위로 앉힌다. 자리는 신호 세기·방향과 상관없고, 화면을 열 때와 사람이 들고 날 때 다시 섞는다. 위치 권한을 쓰지 않는다. 모임 코드로 켰으면 간판에 공간 이름을 띄운다.
- **오늘 스친 사람:** 최근 24시간 안에 블루투스로 감지됐던 사람을 '오늘·어제'로만 묶어 보여 주고, 떠난 뒤에도 호감을 보낼 수 있다(하루 3명 한도에 포함). 감지 시각은 보여 주지 않고, 모임 코드로 만났으면 모임 이름만 붙인다. 차단한 사람은 빠진다. 서버는 24시간이 지나면 이 기록을 지운다 (2026-12-20 결정, 24시간은 추측값).
- **먼 거리 연결:** GPS·거리 기반 목록은 첫 버전에 넣지 않는다. 떠난 뒤의 연결은 '오늘 스친 사람'으로 대신한다 (2026-12-20 결정).
- **이 공간의 호감 흐름:** 공간 전체 호감 합계만 보여 준다. 주변 10명 이상일 때만, 몇 분씩 늦춰 묶어서 보여 준다 (숫자는 추측값).
- **받은 호감 수:** 주변 5명 미만이면 숫자를 숨긴다.
- **지원 버전:** Android 12(API 31) 이상만 지원한다. 블루투스는 `BLUETOOTH_SCAN`·`BLUETOOTH_ADVERTISE` 에 `neverForLocation` 을 선언하고 위치 권한은 요청하지 않는다 (2026-12-20 결정).
- **힌트의 장소:** 첫 버전은 직접 입력만 받는다. "현재 위치 붙이기"는 위치기반서비스사업 신고를 확인한 뒤 넣는다 (2026-12-20 결정).
- **본인인증:** PASS 연동은 인터페이스만 두고 가짜 구현으로 동작시킨다. 실제 업체는 나중에 정한다.
- **다음 버전:** 매칭 후 서로 찾기 (둘 다 켰을 때 10분, 가까울수록 밝기·진동). 첫 버전에는 넣지 않는다.

## 아직 추측인 값

추천 문구 3개, 상의 색 10개 이름, 신고 사유 4개, 종료 질문 5개, 정지 기간(7일·영구), 호감 흐름 기준(10명, 30분), 스친 사람 보관 기간(24시간)은 프로토타입에 넣은 제안값이다. 카카오 로그인 버튼과 PASS 인증 창은 출시 때 각 회사 가이드를 따른다.
