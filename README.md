<p align="center">
  <img src="docs/icon/cashnote-icon-512.png" width="96" alt="포켓장부 아이콘" />
</p>

<h1 align="center">포켓장부</h1>

<p align="center"><sub>개발명 CashNote</sub></p>

<p align="center">
  회원가입 없이 바로 쓰는 오프라인 우선 가계부 Android 앱<br/>
  외화 지출은 한국수출입은행 환율로 자동 환산하고, 데이터는 내 기기에만 저장합니다.
</p>

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=com.namhs.cashnote">Google Play</a> ·
  <a href="https://namhs-dev.github.io/CashNote/faq">자주 묻는 질문</a> ·
  <a href="https://namhs-dev.github.io/CashNote/privacy-policy">개인정보처리방침</a>
</p>

## 스크린샷

| 월별 내역 | 외화 입력 | 통계 | 반복 거래 |
|---|---|---|---|
| <img src="docs/store/screenshots/01-home.png" width="160"/> | <img src="docs/store/screenshots/02-foreign-edit.png" width="160"/> | <img src="docs/store/screenshots/03-statistics.png" width="160"/> | <img src="docs/store/screenshots/06-recurring.png" width="160"/> |

| 카드 결제 기록 대기 | 빠른 기록 | 카테고리 관리 | 다크 모드 |
|---|---|---|---|
| <img src="docs/store/screenshots/07-card-payment.png" width="160"/> | <img src="docs/store/screenshots/08-quick-record.png" width="160"/> | <img src="docs/store/screenshots/04-category-manage.png" width="160"/> | <img src="docs/store/screenshots/05-home-dark.png" width="160"/> |

스크린샷은 기기 없이 Roborazzi로 렌더링해 생성합니다 (`app/src/test/.../store`).

## 주요 기능

**기록**
- **내역**: 금액·카테고리·결제수단·날짜·메모 기록, 월 합계, 밀어서 삭제와 실행 취소
- **외화 지출**: 저장 시점 환율로 원화 자동 환산, 원금액과 적용 환율을 함께 보관, 오프라인이면 마지막 환율 사용
- **카드 할부**: 개월 수만큼 매달 나눠 기록, 무이자·유이자 회차별 예상 금액, 할부 전체 수정·삭제
- **반복 거래**: 월세·구독료를 결제일에 자동 기록, 금액이 매번 다른 결제는 알림이나 대기 목록에서 입력
- **카드 결제 알림 자동 입력**: 카드사 앱·카카오톡·문자 알림에서 금액만 찾아 두고, 확인한 뒤 저장
- **빠른 기록**: 위젯·빠른 설정 타일·앱 아이콘 바로가기·알림에서 입력 화면 바로 열기

**확인**
- **통계**: 카테고리별 지출 도넛 차트, 주·월·년·원하는 기간 선택
- **예산과 알림**: 월 예산 80%·초과 알림, 매일 기록 리마인더
- **홈 화면 위젯·알림창 지출 요약**: 앱을 열지 않고 이번 달 지출과 남은 예산 확인

**데이터와 보안**
- **앱 잠금**: PIN과 지문·얼굴 인식, 잠금 중에는 알림·위젯의 금액 숨김
- **백업과 복원**: 내역과 설정을 백업 파일 하나로 원하는 곳에 저장하고 복원, CSV 내보내기
- **회원가입·광고 없음**: 가계부 데이터는 앱 자체 서버로 보내지 않음 ([Android 자동 백업 범위](docs/tech-notes.md))

**사용성**
- **화면**: 라이트·다크 테마, 카테고리 끌어서 순서 변경, 화면 전환 애니메이션과 진동(시스템 설정을 따름)
- **안내**: 첫 실행 온보딩, 자주 묻는 질문, Play 인앱 업데이트

## 기술 스택

| 분야 | 사용 기술 |
|---|---|
| 언어·UI | Kotlin, Jetpack Compose (Material 3), Navigation Compose (type-safe) |
| 아키텍처 | MVI + Clean Architecture (presentation / domain / data), 단일 `:app` 모듈 |
| DI | Hilt |
| 로컬 저장소 | Room (Single Source of Truth), DataStore |
| 네트워크 | Retrofit, OkHttp, kotlinx.serialization |
| 비동기 | Coroutines, Flow |
| 백그라운드 | WorkManager |
| 모니터링 | Firebase Crashlytics |
| 앱 업데이트 | Play In-App Updates (app-update-ktx) |
| UI 보조 | Reorderable (`sh.calvin.reorderable`, 끌어서 순서 변경), AndroidX Browser (Custom Tabs) |
| 홈 화면 위젯 | Jetpack Glance |
| 보안 | AndroidX Biometric (앱 잠금 지문·얼굴 인식) |
| 라이선스 고지 | AboutLibraries |
| 테스트 | JUnit, kotlinx-coroutines-test, Turbine, Room 계측 테스트, Robolectric, Roborazzi |
| 품질·CI | ktlint, GitHub Actions (ktlint·빌드·단위 테스트, PR 제목 규칙 검사, 환율 JSON·문서 GitHub Pages 배포) |

minSdk 26 · targetSdk 37

## 아키텍처

```mermaid
flowchart LR
    subgraph presentation
        Screen -- Intent --> ViewModel
        ViewModel -- "UiState (StateFlow)" --> Screen
        ViewModel -- "SideEffect (Channel)" --> Screen
    end
    subgraph domain
        UseCase
        RepoIF["Repository 인터페이스"]
    end
    subgraph data
        RepoImpl["Repository 구현"]
        Room[(Room)]
        API["환율 JSON (GitHub Pages)"]
        Worker["WorkManager"]
    end
    ViewModel --> UseCase --> RepoIF
    Worker -- 하루 한 번 --> UseCase
    RepoImpl -. 구현 .-> RepoIF
    RepoImpl --> API
    RepoImpl -- 저장 --> Room
    Room -- Flow --> RepoImpl
```

- **UI는 Room Flow만 구독합니다.** 네트워크 응답은 먼저 Room에 저장되고, 화면은 DB 변경을 따라 갱신됩니다. 그래서 오프라인에서도 같은 화면이 그대로 동작합니다.
- **MVI**: 화면마다 `UiState`(불변) / `Intent` / `SideEffect` Contract를 두고, 공통 `MviViewModel`이 `StateFlow`와 `Channel`을 관리합니다. Composable은 ViewModel을 연결하는 Route와 상태만 받는 Screen으로 나눠 Preview와 테스트를 쉽게 했습니다.
- **domain은 순수 Kotlin**입니다. Android·Room·Retrofit에 의존하지 않고, 변환은 data 계층의 mapper에서만 합니다.

```
com.namhs.cashnote
├─ data/          # local(Room), remote(Retrofit), repository, worker, notification, file(CSV), network(연결 상태)
├─ domain/        # model, repository 인터페이스, usecase
├─ presentation/  # 화면별 Screen·ViewModel·Contract, theme, navigation
└─ di/            # Hilt 모듈
```

## 기술적 고민

핵심 6개만 요약했습니다. 나머지 결정과 자세한 내용은 [기술적 고민 전체 기록](docs/tech-notes.md)에 있습니다.

**환율 API 키를 APK에서 빼기**
앱이 API를 직접 호출하면 인증키가 APK에 들어갑니다. 서버를 두는 대신 GitHub Actions가 환율을 받아 GitHub Pages에 JSON으로 올리고 앱은 그 파일만 읽어, API 호출 수가 사용자 수와 무관합니다. GitHub 예약 실행이 며칠씩 돌지 않는 문제는 외부 예약 서비스의 호출로 보완했고, 받기에 실패하면 이전 환율이 남습니다.

**반복 거래를 두 번 기록하지 않기**
결제일 처리는 매일 도는 작업과 앱 시작 때 겹쳐 실행될 수 있습니다. 마지막 처리일을 조건부 `UPDATE`로 갱신하고, 성공한 쪽만 같은 트랜잭션에서 거래를 넣어 DB 수준에서 중복을 막았습니다.

**카드 결제 알림은 금액만 읽기**
카드사마다 문구가 달라 가맹점·할부 해석은 포기하고 금액만 찾아, 저장 전에 사용자가 확인하게 했습니다. 알림 원문은 저장하거나 로그에 남기지 않습니다. 재부팅 뒤 다시 올라온 알림은 게시 시각이 아닌 메시지 자체의 시각으로 걸러 냅니다.

**백업 형식과 DB 스키마 분리**
백업 파일에 DB 버전 대신 별도 `formatVersion`을 두어, 스키마가 바뀌어도 예전 백업을 읽을 수 있습니다. 복원은 검증을 통과한 뒤 트랜잭션 하나로 처리합니다. DB는 `fallbackToDestructiveMigration` 없이 버전 1부터 최신까지의 마이그레이션을 테스트합니다.

**포그라운드 서비스 없는 알림창 요약**
항상 떠 있는 알림을 위해 할 일 없는 프로세스를 붙잡아 두는 대신, 지울 수 있는 일반 알림을 택했습니다. 사용자가 지우면 그 뜻을 따르고, 지출이 늘거나 날짜가 바뀌거나 기기를 재부팅하는 등 정해 둔 때에만 다시 띄웁니다.

**"아직 모름"을 상태로 두기**
저장된 값을 읽기 전에 기본값으로 그리면, 권한이 있는데도 경고가 잠깐 보였다 사라집니다. 확인 전 상태를 "없음"·"꺼짐"과 구분해, 값이 확인된 뒤에만 경고와 애니메이션을 보여 줍니다.

## 빌드 방법

환율은 GitHub Actions가 하루 두 번 한국수출입은행에서 받아 GitHub Pages(`exchange-rates.json`)로 제공하므로, 앱을 빌드할 때 API 인증키는 필요 없습니다.

1. Firebase 콘솔에서 받은 `google-services.json`을 `app/`에 둡니다. (저장소에는 포함하지 않습니다.)
2. 빌드와 테스트
   ```bash
   ./gradlew assembleDebug
   ./gradlew testDebugUnitTest
   ./gradlew connectedDebugAndroidTest   # 기기 연결 필요
   ```

## 개발 방식

- GitHub Issues·Milestones로 기능 단위 계획
- `feature/<이슈번호>-<설명>` 브랜치 → `dev` squash merge → `main` 릴리스
- 커밋·PR 제목은 `<type>: <설명>` 규칙, CI에서 검사
- AI 코딩 도구(Claude Code)를 함께 사용했습니다. 이슈마다 설계 방향과 범위를 정해 작은 단위로 맡기고, 모든 변경은 직접 검토한 뒤 커밋했습니다. 아키텍처와 코드 규칙은 [CLAUDE.md](CLAUDE.md)에 정리해 일관성을 유지했습니다.

## 앞으로의 계획

자세한 일정은 [Milestones](https://github.com/namhs-dev/CashNote/milestones)에서 볼 수 있습니다.

© 2026 namhs-dev. All rights reserved.
