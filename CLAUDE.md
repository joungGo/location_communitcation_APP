# LoComm

위치 기반 커뮤니케이션 앱. 안드로이드 먼저.

- `android/`: Kotlin + Jetpack Compose 앱. 독립 Gradle 빌드라 `android/` 안에서 `./gradlew`를 실행한다.
- `server/`: Spring Boot(Kotlin) API. 마찬가지로 `server/` 안에서 `./gradlew`를 실행한다.
- `design/`: 화면·토큰 기준. UI 작업 전에 `design/design.md`를 읽는다. 색·글자는 `LoCommTheme`의 시맨틱 이름만 쓴다.
- `docs/tech-design.md`: 6단계 기술 설계(아키텍처, 데이터 모델, API, BLE 감지·익명 규칙, ADR). 서버·감지·API 작업 전에 읽고, 결정을 바꾸면 ADR 표에 새 줄을 더한다.

## 명령

- 서버 검사+테스트: `cd server && ./gradlew check` (도커가 떠 있어야 한다. 테스트가 PostgreSQL 컨테이너를 띄운다)
- 서버 로컬 실행: `cd server && ./gradlew bootTestRun --args='--spring.profiles.active=local'` (도커 PostgreSQL, 가짜 카카오 로그인 `fake-1`, 가짜 본인인증)
- 앱 포맷 검사+단위 테스트: `cd android && ./gradlew spotlessCheck testDebugUnitTest` (Android SDK 필요)
- 포맷 자동 정리: 각 폴더에서 `./gradlew spotlessApply`

## 함정

- 두 빌드는 루트에서 묶여 있지 않다. 루트에서 `./gradlew`를 찾지 말 것.
- 클라우드 세션에서는 Android SDK(dl.google.com)를 못 받을 수 있다. 그때 앱 검증은 GitHub Actions CI 결과로 한다.
- 위치 권한(특히 백그라운드 위치)은 Android 버전별로 요청 흐름이 다르다. 권한 관련 변경은 실제 기기나 에뮬레이터 결과를 같이 보고한다.

## 작업을 끝낼 때

완료 기준을 먼저 적고, 실제로 실행한 테스트 명령과 결과를 보고에 붙인다.
