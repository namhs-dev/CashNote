# 포켓장부 (개발명 CashNote)

오프라인 우선 가계부 Android 앱. 포트폴리오용 1인 프로젝트.

## 이름 규칙
- 사용자에게 보이는 앱 이름은 "포켓장부"다. 새 문자열에 CashNote를 쓰지 않는다.
- 앱이 만드는 파일(CSV 내보내기 등)의 이름 접두어는 pocketjangbu-, 문의 메일은 namhs.dev+pocketjangbu@gmail.com이다.
- 아래는 옛 이름이 남아 있어도 바꾸지 않는다.
  - 패키지명 com.namhs.cashnote: Play에 올린 뒤에는 바꿀 수 없다.
  - 클래스명(CashNoteTheme 등): 사용자에게 보이지 않는다.
  - DB 파일 cashnote.db와 backup_rules.xml·data_extraction_rules.xml 안의 같은 경로: 바꾸면 기존 데이터와 자동 백업이 끊긴다.
  - GitHub 저장소 이름과 개인정보처리방침 URL: 바꾸면 Play에 등록한 주소가 깨진다.
  - 아이콘 원본 파일 이름(docs/icon/cashnote-icon*): 저장소 안 파일이라 사용자에게 보이지 않는다.

## 기술 스택
- Kotlin, Jetpack Compose (Material3)
- 아키텍처: MVI + Clean Architecture (presentation / domain / data)
- DI: Hilt
- 로컬 DB: Room (Single Source of Truth)
- 네트워크: Retrofit2 + OkHttp + kotlinx.serialization (한국수출입은행 환율 API)
- 비동기: Coroutines + Flow
- 패키지: `com.namhs.cashnote`, 단일 `:app` 모듈, minSdk 26

## 빌드 / 테스트
- 빌드: `./gradlew assembleDebug` (Windows: `gradlew.bat assembleDebug`)
- 단위 테스트: `./gradlew testDebugUnitTest`
- 계측 테스트: `./gradlew connectedDebugAndroidTest`
- 코드 수정 후 커밋 제안 전에 빌드가 통과하는지 확인한다.

## 패키지 구조
```
com.namhs.cashnote
├─ data/
│  ├─ file/         # CSV 내보내기 파일
│  ├─ local/        # Room: entity, dao, database, converter
│  ├─ network/      # 네트워크 연결 상태
│  ├─ notification/ # 알림 채널·발송
│  ├─ remote/       # Retrofit: api, dto
│  ├─ repository/   # Repository 구현체, mapper
│  └─ worker/       # WorkManager: 환율 동기화, 기록 알림
├─ domain/
│  ├─ model/        # 순수 Kotlin 도메인 모델
│  ├─ repository/   # Repository 인터페이스
│  └─ usecase/      # UseCase (기능 1개 = 클래스 1개)
├─ presentation/
│  ├─ base/         # MviViewModel
│  ├─ component/    # 공통 Composable
│  ├─ navigation/   # 내비게이션
│  ├─ <feature>/    # Screen, ViewModel, Contract(State/Intent/Effect)
│  └─ theme/
└─ di/              # Hilt 모듈
```

## 아키텍처 규칙
- domain은 Android/Room/Retrofit 의존성을 갖지 않는다.
- UI 이벤트 처리 흐름: Screen → Intent → ViewModel → UseCase → Repository.
- ViewModel은 Repository를 직접 호출하지 않고 UseCase만 호출한다.
- UseCase는 `operator fun invoke()` 하나만 노출한다.
- MVI Contract: 화면마다 `UiState`(data class, 불변), `Intent`(sealed interface), `SideEffect`(sealed interface, 일회성 이벤트).
- State는 `StateFlow`, SideEffect는 `Channel` → `Flow`로 노출한다.
- 화면 ViewModel은 `presentation/base/MviViewModel`을 상속하고, Intent는 `onIntent()` 하나로 받는다.
- Contract는 `presentation/<feature>/<Feature>Contract.kt` 한 파일에 `<Feature>UiState` / `<Feature>Intent` / `<Feature>SideEffect`로 둔다.
- State는 `setState { copy(...) }`로만 바꾼다. 내비게이션·스낵바 같은 일회성 이벤트는 State에 넣지 않고 `postSideEffect()`로 보낸다.
- Route는 State를 `collectAsStateWithLifecycle()`로 구독하고, SideEffect는 `LaunchedEffect`에서 수집한다. Screen에는 State와 `onIntent` 람다만 넘긴다.
- Room이 유일한 데이터 소스다. 네트워크 응답은 Room에 저장하고, UI는 Room Flow만 구독한다.
- Entity ↔ Domain, DTO ↔ Entity 변환은 data 계층의 mapper에서만 한다.
- API 키는 `local.properties` → `BuildConfig`로 주입한다. 키를 코드나 커밋에 넣지 않는다.
  - 환율 API 키 이름은 `EXCHANGE_RATE_API_KEY`(local.properties 키 = 환경 변수 = `BuildConfig` 필드). 없으면 빈 문자열로 빌드된다.
  - CI는 GitHub Secrets의 같은 이름을 환경 변수로 받는다. 환경 변수가 local.properties보다 우선한다.

## 코드 스타일
- Kotlin 공식 코드 스타일을 따른다.
- Composable은 상태를 받는 Stateless Screen과 ViewModel을 연결하는 Route로 나눈다.
- 문자열은 `strings.xml`에 둔다.
- 주석과 커밋 메시지는 한국어로 작성한다.

## Git 규칙
- 브랜치
  - 작업: `feature/<이슈번호>-<설명>`, `fix/<이슈번호>-<설명>`. `dev`에서 분기한다. (릴리스 중 수정은 `release/<버전>`에서 분기하고 그쪽으로 PR, squash 머지. 기본 브랜치가 아니라 `Closes`로 이슈가 자동으로 닫히지 않으므로 머지 후 이슈는 직접 닫는다)
  - 릴리스: `release/<버전>`. `dev`에서 분기한다.
  - 핫픽스: `hotfix/<버전>`. `main`에서 분기한다.
- `main`, `dev`에 직접 커밋하거나 push하지 않는다.
- 커밋 메시지: `<type>: <설명> (#이슈번호)`, type은 feat / fix / refactor / style / chore / docs / test.
- 작업 브랜치의 PR 대상은 `dev`, 본문 첫 줄에 `Closes #<이슈번호>`.
- PR 제목: `<type>: <설명>` 형식으로 쓰고, 이슈 번호를 넣지 않는다. squash 머지 시 PR 제목이 dev 커밋 메시지가 되고 PR 번호는 GitHub이 붙인다. CI(PR Title)가 검사한다.
- 머지 방식: 작업 브랜치 → `dev`는 squash, `release/<버전>` → `main`, `hotfix/<버전>` → `main`, `main` → `dev`는 "Create a merge commit".
- 릴리스 흐름: `dev`에서 `release/<버전>` 생성 → release에서 버전 올리기·README·QA (작은 수정은 release에 바로, 큰 수정은 release에서 작업 브랜치를 따서 머지) → release에서 AAB 빌드·Play 업로드 → Play 출시 후 release → `main` PR, `main`에 `v<버전>` 태그와 GitHub Release, `main` → `dev` PR. PR 제목은 release → `main`이 `chore: v<버전> 릴리스`, `main` → `dev`가 `chore: v<버전> 릴리스를 dev에 반영`.
- 핫픽스: `main`에서 `hotfix/<버전>` → `main` 머지와 태그, `main` → `dev` PR.
- 이슈 제목: type 접두어 없이 할 일만 쓴다. 종류는 라벨로 구분한다.

## 작업 방식 (중요)
- 작업은 아주 작은 단위로 나눠서 진행한다. 한 번에 한 단계만 한다.
- 코드를 수정하기 전에 무엇을 바꿀지 먼저 설명하고 확인을 받는다.
- 커밋은 직접 하지 않고, 변경 사항을 요약하고 커밋 메시지를 제안한 뒤 멈춘다.
- 이슈 범위를 벗어나는 수정은 하지 않는다. 필요하면 별도 이슈로 제안한다.
- 새 라이브러리는 `gradle/libs.versions.toml`에 추가하고, 추가 이유를 설명한다.
