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

- **내역 기록**: 금액, 카테고리, 결제수단(현금·카드·계좌이체·기타), 날짜, 메모. 월 수입·지출 합계, 밀어서 삭제와 실행 취소
- **외화 지출 자동 환산**: 통화와 외화 금액을 입력하면 저장 시점 환율로 원화 환산, 원금액·적용 환율을 함께 보관
- **환율 동기화**: WorkManager로 하루 한 번 갱신, 오프라인이면 마지막 환율과 갱신 시각 표시, 설정에서 환율 출처(한국수출입은행) 표시
- **통계**: 카테고리별 지출 도넛 차트와 비율, 주·월·년·원하는 기간 선택
- **반복 거래**: 월세·구독료처럼 매달 나가는 결제를 결제일에 자동 기록, 금액이 매번 다른 결제는 입력할 때까지 홈 카드와 입력 대기 목록에 남겨 알림이나 목록에서 금액 입력
- **카드 결제 알림 자동 입력**: 카드사 앱·카카오톡 알림톡·문자 알림에서 금액만 찾아 기록 대기에 모으고, 확인한 뒤 저장(설정에서 켜기, 알림 원문은 저장하지 않고 기기 안에서만 처리). 취소 알림은 홈에 한 줄로 안내
- **앱 잠금**: PIN 4자리와 지문·얼굴 인식, PIN을 잊으면 휴대폰 잠금으로 본인 확인 후 재설정, 잠금 중에는 알림·위젯의 금액 숨김
- **홈 화면 위젯**: 이번 달 지출과 남은 예산, [+]로 입력 화면 바로 열기
- **알림창 지출 요약**: 알림창에 이번 달 지출과 남은 예산, [기록하기]로 입력 화면 바로 열기(설정에서 켜기). 밀어서 지우면 지출이 늘거나 다음 날이 될 때 다시 표시, 휴대폰 잠금화면과 앱 잠금 중에는 금액 숨김
- **백업과 복원**: 내역·카테고리·예산·반복 거래·반복 거래 입력 대기·설정을 백업 파일로 기기·Google 드라이브 등 원하는 곳에 저장하고 복원
- **예산과 알림**: 월 예산 80%·초과 알림, 매일 기록 리마인더
- **빠른 기록**: 앱 아이콘 바로가기, 빠른 설정 타일, 기록 알림의 "바로 기록" 버튼, 알림창 지출 요약의 [기록하기]로 입력 화면 바로 열기. 설정 > 빠른 기록 방법에서 위젯·타일·바로가기·알림창·카드 결제 알림을 한눈에 보고, 지원하는 기기에서는 위젯과 타일을 바로 추가
- **첫 실행 안내와 도움말**: 주요 기능을 소개하는 온보딩, 설정에서 다시 보기, 자주 묻는 질문(앱 안 브라우저 창)
- **앱 업데이트 안내**: Play 인앱 업데이트로 새 버전 권장, 지원이 끝난 버전은 업데이트 후 사용, 업데이트 후 처음 열 때 바뀐 점 안내
- **부드러운 화면 전환과 진동**: 목록 삭제·복원, 하위 화면 좌우 전환과 예측 뒤로 가기, 사용법 보기 장 넘김, 금액 숫자 굴림, 도넛 차트·예산 막대 채움과 80%·100% 색 전환. 시스템 설정에서 애니메이션을 끄면 바로 표시. 저장·밀어서 삭제·PIN 오류 때 짧은 진동(휴대폰의 터치 진동 설정을 따름)
- **카테고리 관리**(끌어서 순서 변경), **CSV 내보내기**(결제수단 열 포함), **화면 테마**(라이트·다크·시스템 설정), **오픈소스 라이선스 화면**
- 회원가입·광고 없음. 가계부 데이터는 앱 자체 서버로 보내지 않음 (Android 자동 백업은 아래 참고)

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

**금액은 `Long`(원 단위), 외화는 `BigDecimal`**
부동소수점 오차를 피하려고 원화는 정수로, 외화 원금액과 환율은 `BigDecimal`로 저장합니다. 외화 거래에는 저장 시점의 적용 환율을 함께 남겨, 나중에 환율이 바뀌어도 과거 기록의 원화 금액이 변하지 않습니다.

**스키마 변경과 마이그레이션**
`exportSchema`로 버전별 스키마를 저장소에 남기고, 외화·결제수단 등 필드 추가는 Room `AutoMigration`으로 처리했습니다. 기존 사용자 데이터를 지우는 `fallbackToDestructiveMigration`은 쓰지 않습니다.
카테고리 정렬 순서 컬럼을 더할 때는 기본값(0)만으로는 기존 사용자의 순서가 뒤섞이므로, `AutoMigrationSpec.onPostMigrate`에서 지금까지 보이던 순서(id)를 같은 업그레이드 트랜잭션 안에서 채웠습니다. `MigrationTest`는 버전마다 한 단계씩 데이터가 남는지와, 1.0(버전 1)에서 최신까지 한 번에 올리는 경로를 함께 확인합니다.

**백업 파일 형식은 DB 스키마와 따로**
백업 파일에는 DB 버전이 아니라 따로 정한 `formatVersion`을 넣어, 스키마가 바뀌어도 파일 형식이 그대로면 예전 백업을 읽을 수 있게 했습니다. 복원은 앱 이름·형식 버전·내용 검증을 모두 통과한 뒤에만 `@Transaction` 하나로 기존 데이터를 지우고 넣으므로, 중간에 실패해도 데이터가 반쯤 섞이지 않습니다.

**반복 거래는 같은 결제일을 한 번만**
결제일 처리는 매일 도는 작업과 앱을 열 때 모두 실행되어 겹칠 수 있습니다. 기록할 때 `WHERE last_recorded_date IS :expectedLast` 조건으로 마지막 처리일을 갱신하고, 이 갱신이 성공한 쪽만 같은 트랜잭션 안에서 거래를 넣어 같은 결제일이 두 번 기록되지 않게 했습니다.

**비율 합이 100%가 되게**
항목마다 반올림하면 합이 99%나 101%가 되므로, 최대 나머지 방식(내림 후 나머지가 큰 항목부터 1%씩)으로 나누고 부동소수점 대신 정수 연산을 썼습니다.

**알림은 AlarmManager가 아니라 WorkManager**
리마인더는 정확한 시각이 필요하지 않고, Android 14부터 정확한 알람 권한이 기본으로 거부됩니다. 그래서 재부팅 후에도 예약이 유지되는 WorkManager를 썼습니다. 24시간 주기 작업은 실행 시각이 조금씩 밀리므로, 다음 지정 시각에 한 번만 실행하는 작업을 예약하고 알림이 울릴 때마다 다음 날 같은 시각을 다시 예약합니다.

**카테고리 삭제는 외래 키 `RESTRICT`**
거래가 남아 있는 카테고리를 지우면 기록의 의미가 사라지므로, DB 수준에서 삭제를 막았습니다.

**자동 백업 범위 지정**
백업 규칙에 거래 DB와 설정만 포함하고, CSV 내보내기 파일과 Firebase 설치 식별 파일은 제외했습니다. Android 자동 백업(Google 계정)은 종단간 암호화가 가능한 기기에서만 동작합니다.

**edge-to-edge와 키보드**
`enableEdgeToEdge()` 환경에서는 `adjustResize`가 화면 크기를 줄이지 않아, 입력 화면에 `imePadding()`을 적용해 메모 입력창이 키보드에 가려지지 않게 했습니다.

**환율 API 키를 앱에서 빼고 GitHub Pages로 제공**
1.0은 앱이 한국수출입은행 API를 직접 호출해 인증키가 APK에 들어 있었습니다. 1.1부터는 GitHub Actions가 Secret에 둔 키로 하루 두 번 환율을 받아 GitHub Pages에 `exchange-rates.json`으로 올리고, 앱은 이 파일만 읽습니다. 그래서 키가 APK에 들어가지 않고, API 호출은 사용자 수와 관계없이 하루 몇 번으로 고정됩니다. 받은 파일의 날짜가 저장된 환율보다 오래되면 덮어쓰지 않으므로, 예약 실행이 멈춰도 환율이 과거로 돌아가지 않습니다.

**GitHub 예약 실행이 돌지 않을 때**
워크플로의 `schedule`(cron)이 며칠 동안 한 번도 실행되지 않았습니다. 그래서 예약 전용 워크플로를 따로 두고, 외부 예약 서비스(cron-job.org)가 매일 12:50, 15:50에 이 워크플로를 `workflow_dispatch`로 호출하게 했습니다. GitHub 예약(12:41, 15:41)은 보조로 남겨 두었습니다. 호출에 쓰는 토큰은 이 저장소의 Actions 권한만 갖고 1년 뒤 만료됩니다. 환율 받기가 실패하면 배포 전에 멈추므로 이전 환율이 그대로 남습니다.

**강제 업데이트 기준은 GitHub Pages의 `app-version.json`**
앱을 시작할 때 `minVersionCode`·`latestVersionCode`만 담은 파일을 받아, 지원이 끝난 버전이면 닫을 수 없는 즉시 업데이트를, 최신이 아니면 닫을 수 있는 유연 업데이트를 Play 인앱 업데이트로 띄웁니다. Firebase Remote Config 대신 정적 파일을 써서 새 SDK와 수집 데이터가 늘지 않았습니다. 타임아웃은 3초로 짧게 두고, 실패하거나 오프라인이면 앱을 그대로 실행합니다.

**카드 결제 알림은 문구를 해석하지 않고 금액만**
카드사마다 문구가 달라 가맹점·할부 같은 내용은 읽지 않고, 출처 → 취소 여부 → 금액 순서로만 판정합니다. 카드사 앱·카카오톡·문자 앱이 아닌 알림은 내용을 꺼내기 전에 버리고, 카카오톡·문자는 채널 이름이나 문자 첫머리가 카드사 이름일 때만 읽습니다. 알림 원문은 메모리에서 판정에만 쓰고 저장하거나 로그·Crashlytics에 남기지 않으며, 저장 전에는 항상 사용자가 확인합니다.

**다시 올라온 알림은 메시지 시각으로 거르기**
기기를 다시 켜면 문자 앱이 읽지 않은 알림을 다시 올려 같은 결제가 또 잡혔습니다. 알림이 올라온 시각 대신 메시지 자체의 시각을 쓰고, 카드사 앱은 앱마다·알림톡과 문자는 (출처, 카드사)마다 마지막으로 처리한 시각을 저장해 그보다 이르거나 같은 메시지는 버립니다. 같은 결제가 알림톡과 문자로 함께 오는 경우는 다른 출처끼리만 3분 안의 같은 카드사·금액을 중복으로 봅니다.

**앱 잠금 값은 자동 백업에서 빼기**
PIN은 무작위 salt와 PBKDF2(HMAC-SHA256)로 변환한 값만 저장하고, 5번 틀릴 때마다 기다리는 시간을 늘립니다. 잠금 값은 설정과 다른 DataStore 파일에 두어 자동 백업 규칙에 넣지 않았으므로, 다른 기기로 복원해도 모르는 PIN에 갇히지 않습니다.

**위젯 갱신을 한 곳에서**
거래 저장·삭제, 반복 거래 기록, 백업 복원, 예산 변경, 앱 잠금 켜기·끄기, 달 바뀜마다 위젯을 따로 갱신하지 않고, 이 값들을 모은 Flow 하나를 앱이 사는 동안 구독해 바뀔 때만 다시 그립니다. 연달아 바뀌면 `conflate`로 마지막 값만 그리고, 위젯이 없으면 그리지 않습니다.

**알림창 요약은 지울 수 있는 일반 알림으로**
늘 떠 있게 하려면 포그라운드 서비스가 필요하지만, 할 일 없이 프로세스를 붙잡아 두게 되고 Android 14부터는 그런 알림도 사용자가 지울 수 있습니다. 그래서 서비스 없이 지울 수 있는 일반 알림으로 두고, 지운 뜻을 따르도록 다시 띄우는 때를 정했습니다. 보이는 동안에는 위젯과 같은 Flow를 따라 내용만 고치고, 지운 뒤에는 같은 달 지출이 늘었을 때, 다음 날 0시(WorkManager), 재부팅·시계 변경·앱 업데이트(BroadcastReceiver) 때만 다시 띄웁니다. 금액은 `VISIBILITY_PRIVATE`와 공개용 알림으로 휴대폰 잠금화면에서 가리고, 앱 잠금 중에는 금액을 읽지 않고 "잠금 중"만 보입니다.

**"아직 모름"을 상태로 따로 두기**
화면은 저장된 값을 읽기 전에 기본값으로 먼저 그려집니다. 카드 결제 알림 설정의 권한을 "없음"으로 시작하면 들어오는 동안 빨간 경고가 잠깐 보였다 사라지고, 리마인더를 "꺼짐"으로 시작하면 켜 둔 사람에게도 알림 시간 행이 들어올 때마다 펼쳐졌습니다. 그래서 확인 전을 `null`이나 "읽었음" 값으로 따로 두고, 경고는 "켜짐이고 권한 없음"이 확인됐을 때만, 펼침 애니메이션은 값을 읽은 뒤 사용자가 바꿀 때만 보이게 했습니다. 권한은 전환 애니메이션이 끝나는 `ON_RESUME`보다 앞선 `ON_START`에서 먼저 확인합니다. 테스트에서는 시계를 한 프레임씩 넘겨, 값을 읽은 첫 프레임에 행이 이미 다 펼쳐져 있는지까지 확인합니다.

**한글은 띄어쓰기에서만 줄바꿈**
Android는 한글을 음절마다 줄을 바꿀 수 있는 곳으로 보아, 말풍선과 안내 문장이 "기" / "록"처럼 단어 중간에서 끊겼습니다. 단어 안의 글자 사이에 보이지 않는 잇기 문자(U+2060)를 넣어 띄어쓰기에서만 줄이 바뀌게 했습니다. 이 문자가 스크린리더와 테스트의 글자 찾기를 방해하지 않도록, 화면에는 바꾼 글을 그리고 접근성 정보에는 원래 문장을 넣었습니다.

**연타해도 화면이 한 번만 열리게**
버튼을 빠르게 두 번 누르면 같은 화면이 두 번 쌓였습니다. 흔한 방법은 "지금 화면이 RESUMED일 때만 이동"이지만, 저장을 마치고 자동으로 돌아가는 이동은 화면이 들어오는 애니메이션 중이나 앱을 내린 사이에 일어날 수 있어 함께 막혔습니다. 그래서 이동을 부른 화면이 아직 백스택 맨 위인지(`currentBackStackEntry`의 id)만 확인합니다. 첫 이동이 맨 위를 바로 바꾸므로 두 번째 이동은 버려지고, 비동기로 오는 자동 이동은 막히지 않습니다.

**하단 탭 바를 화면 영역에서 빼기**
탭 바를 Scaffold의 `bottomBar`에 두면, 탭 화면과 하위 화면을 오갈 때 NavHost 영역이 탭 바 높이만큼 한 번에 줄거나 늘어 빠져나가는 화면이 위아래로 밀렸습니다. NavHost는 늘 전체 높이를 쓰고 탭 화면만 실제로 잰 탭 바 높이만큼 아래를 비우게 한 뒤, 탭 바는 그 위에 겹쳐 화면 전환과 같은 300ms 동안 밀려 오르내리게 했습니다. 탭 바가 숨어 있는 동안에도 마지막 높이를 유지하므로, 오가는 동안 어느 화면도 크기가 바뀌지 않습니다.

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
