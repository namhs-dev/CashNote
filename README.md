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

<p align="center">
  <a href="https://github.com/namhs-dev/CashNote/actions/workflows/ci.yml?query=branch%3Adev"><img src="https://raw.githubusercontent.com/namhs-dev/CashNote/badges/coverage.svg" alt="단위 테스트 커버리지" /></a>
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
- **통계**: 카테고리별 지출 도넛 차트와 비율 막대, 주·월·년·원하는 기간 선택
- **예산과 알림**: 월 예산 80%·초과 알림, 매일 기록 리마인더
- **홈 화면 위젯·알림창 지출 요약**: 앱을 열지 않고 이번 달 지출과 남은 예산 확인

**데이터와 보안**
- **앱 잠금**: PIN과 지문·얼굴 인식, 잠금 중에는 알림·위젯의 금액 숨김
- **백업과 복원**: 내역과 설정을 백업 파일 하나로 원하는 곳에 저장하고 복원, CSV 내보내기
- **회원가입·광고 없음**: 가계부 데이터는 앱 자체 서버로 보내지 않음 ([Android 자동 백업 범위](docs/tech-notes.md))

**사용성**
- **화면**: 라이트·다크 테마, 카테고리 아이콘·색 고르기와 끌어서 순서 변경, 화면 전환 애니메이션과 진동(시스템 설정을 따름)
- **안내**: 첫 실행 온보딩, 자주 묻는 질문, Play 인앱 업데이트

## 기술 스택

| 분야 | 사용 기술 |
|---|---|
| 언어·UI | Kotlin, Jetpack Compose (Material 3), Navigation Compose (type-safe), Glance (위젯) |
| 아키텍처 | MVI + Clean Architecture, 단일 `:app` 모듈, Hilt |
| 로컬 저장소 | Room (Single Source of Truth), DataStore |
| 네트워크 | Retrofit, OkHttp, kotlinx.serialization |
| 비동기·백그라운드 | Coroutines, Flow, WorkManager |
| 보안 | AndroidX Biometric (앱 잠금 지문·얼굴 인식) |
| 배포·모니터링 | Play In-App Updates, Firebase Crashlytics |
| UI 보조 | Reorderable (끌어서 순서 변경), AndroidX Browser (Custom Tabs), AboutLibraries (라이선스 고지) |
| 테스트 | JUnit, kotlinx-coroutines-test, Turbine, Robolectric, Roborazzi, Room 계측 테스트 |
| 품질·CI | ktlint, GitHub Actions |

minSdk 26 · targetSdk 37

## 아키텍처

```mermaid
flowchart TB
    subgraph presentation
        Screen -- Intent --> ViewModel
        ViewModel == "UiState · SideEffect" ==> Screen
    end
    subgraph domain
        UseCase --> RepoIF["Repository 인터페이스"]
    end
    subgraph data
        RepoImpl["Repository 구현"] -- 저장 --> Room[(Room)]
        Room == Flow ==> RepoImpl
        Worker["WorkManager 작업"]
    end
    Pages["환율 JSON (GitHub Pages)"]
    ViewModel -- 호출 --> UseCase
    UseCase == Flow ==> ViewModel
    RepoImpl == Flow ==> UseCase
    RepoImpl -. 구현 .-> RepoIF
    Worker -- 하루 한 번 --> UseCase
    Pages -- 내려받기 --> RepoImpl
```

가는 선은 입력이 저장되는 길, 굵은 선은 바뀐 데이터가 화면으로 올라오는 길입니다.

- **presentation**: 화면마다 `UiState`(불변)·`Intent`·`SideEffect` Contract를 두고, 상태만 받는 Screen을 ViewModel과 분리해 Preview와 테스트를 쉽게 했습니다.
- **domain**: Android·Room·Retrofit에 의존하지 않는 순수 Kotlin입니다.
- **data**: Entity·DTO와 도메인 모델의 변환은 이 계층의 mapper에서만 합니다.

```
com.namhs.cashnote
├─ data/          # local(Room), remote(Retrofit), repository, worker, notification, file(CSV), network(연결 상태)
├─ domain/        # model, repository 인터페이스, usecase
├─ presentation/  # 화면별 Screen·ViewModel·Contract, theme, navigation
└─ di/            # Hilt 모듈
```

## 설계 결정과 이유

핵심 6개의 요약입니다. 나머지와 자세한 내용은 [기술적 고민 전체 기록](docs/tech-notes.md)에 있습니다.

**1. 화면은 Room만 본다**
- **이유**: 네트워크 응답도 Room에 저장하고 화면은 DB의 Flow만 구독하면, 오프라인에서도 똑같이 동작합니다.
- **감수한 것**: 바로 쓸 값도 저장과 변환을 거칩니다.

**2. 서버 없이 환율 받기**
- **이유**: 앱이 API를 직접 호출하면 인증키가 APK에 들어갑니다. GitHub Actions가 환율을 받아 GitHub Pages에 JSON으로 올리고 앱은 그 파일만 읽어, 키가 앱에 없고 API 호출 수도 사용자 수와 무관합니다.
- **감수한 것**: 환율은 하루 두 번만 바뀝니다. GitHub 예약 실행이 빠지는 문제는 외부 예약 서비스로 보완했고, 실패하면 이전 환율이 남습니다.

**3. 할부는 회차마다 거래 한 줄**
- **이유**: 한 줄로 저장하고 조회할 때 나누면 월 합계·통계·예산·위젯·CSV의 계산을 모두 고쳐야 합니다. 저장할 때 나누면 기존 계산이 그 달 회차만 지출로 잡습니다.
- **감수한 것**: 회차 하나만 고칠 수 없습니다. 수정과 삭제는 할부 전체에 적용하고, 원화 카드 지출만 지원합니다.

**4. 회원가입 없는 앱 잠금**
- **이유**: 계정이 없어 PIN을 메일로 되찾을 수 없습니다. 대신 휴대폰 화면 잠금으로 본인을 확인하고 새 PIN을 정합니다. PIN은 salt와 PBKDF2로 변환한 값만 저장합니다.
- **감수한 것**: 휴대폰에 화면 잠금이 없으면 앱 잠금을 켤 수 없고, 휴대폰 잠금을 푸는 사람은 PIN도 새로 정할 수 있습니다.

**5. 카드 결제 알림은 금액만 읽기**
- **이유**: 카드사마다 문구가 달라 잘못 읽기 쉽습니다. 금액만 찾고 저장 전에 사용자가 확인하며, 알림 원문은 저장하거나 로그에 남기지 않습니다.
- **감수한 것**: 가맹점과 할부 개월은 자동으로 채우지 않습니다.

**6. 반복 거래를 두 번 기록하지 않기**
- **이유**: 결제일 처리는 매일 도는 작업과 앱 시작 때 겹쳐 실행될 수 있습니다. 마지막 처리일을 조건부 `UPDATE`로 갱신하고, 성공한 쪽만 같은 트랜잭션에서 거래를 넣어 DB 수준에서 중복을 막았습니다.

## 빌드 방법

환율은 GitHub Pages의 JSON에서 읽으므로 빌드할 때 API 인증키가 필요 없습니다.

1. Firebase 콘솔에서 받은 `google-services.json`을 `app/`에 둡니다. (저장소에는 포함하지 않습니다.)
2. 빌드와 테스트
   ```bash
   ./gradlew assembleDebug
   ./gradlew testDebugUnitTest
   ./gradlew connectedDebugAndroidTest   # 기기 연결 필요
   ```

## 테스트·CI·릴리스

- **테스트**: UseCase·ViewModel은 JVM 단위 테스트, 화면은 Robolectric으로 기기 없이, DAO와 DB 마이그레이션은 기기에서 계측 테스트로 확인합니다.
- **커버리지**: 단위 테스트가 v1.9 기준으로 domain 99%, ViewModel 98%를 검사합니다. 위 배지는 화면과 data를 포함한 전체 수치이고, 계측 테스트는 들어가지 않습니다.
- **CI**: `dev`로 가는 PR마다 ktlint·빌드·단위 테스트와 PR 제목 규칙을 검사합니다.
- **릴리스**: `dev` → `release/<버전>`에서 QA와 Play 출시 → `main`에 머지하고 태그 → `dev`에 반영합니다.

## 개발 방식

- GitHub Issues·Milestones로 기능 단위 계획
- `feature/<이슈번호>-<설명>` 브랜치에서 작업하고 `dev`에 squash merge
- 커밋·PR 제목은 `<type>: <설명>` 규칙
- AI 코딩 도구(Claude Code)를 함께 썼습니다. 이슈마다 설계 방향과 범위를 정해 작은 단위로 맡기고, 모든 변경은 직접 검토한 뒤 커밋했습니다. 아키텍처와 코드 규칙은 [CLAUDE.md](CLAUDE.md)에 정리해 일관성을 유지했습니다.

## 앞으로의 계획

자세한 일정은 [Milestones](https://github.com/namhs-dev/CashNote/milestones)에서 볼 수 있습니다.

© 2026 namhs-dev. All rights reserved.
