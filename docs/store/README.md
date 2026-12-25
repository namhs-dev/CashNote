# Play 스토어 등록 자료

## 휴대전화 스크린샷

| 파일 | 화면 |
|---|---|
| `screenshots/01-home.png` | 내역: 월 합계·예산, 외화 거래, 반복 거래 금액 입력 대기 |
| `screenshots/02-foreign-edit.png` | 입력: 외화(USD)를 원화로 환산 |
| `screenshots/03-statistics.png` | 통계: 카테고리별 지출 도넛 차트 |
| `screenshots/04-category-manage.png` | 카테고리 관리 |
| `screenshots/05-home-dark.png` | 내역 다크 모드: 예산 80% 경고, 카드 결제 기록 대기 |
| `screenshots/06-recurring.png` | 반복 거래: 매달 결제일 자동 기록, 금액 변동은 알림 후 입력 |
| `screenshots/07-card-payment.png` | 카드 결제 기록 대기: 카드 결제 알림에서 찾은 금액을 확인 후 기록 |
| `screenshots/08-quick-record.png` | 빠른 기록 방법: 앱을 열지 않고 위젯·타일·바로가기·알림창·카드 결제 알림으로 기록 |

모두 1080×1920(9:16), 알파 채널 없는 24비트 PNG로 Play 규격에 맞는다.

Play Console에는 01, 02, 03, 06, 07, 08, 04, 05 순서로 올린다(README 스크린샷 표와 같은 순서). 빠른 기록(08)은 카드 결제 대기(07) 바로 뒤에 둬서 "알림에서 바로 기록 → 앱을 열지 않고 기록"으로 이어지게 한다.

## 그래픽 이미지

`feature-graphic.png`: 1024×500, 알파 채널 없는 24비트 PNG. 브랜드 초록 배경에 앱 아이콘, 앱 이름, 문구("기록은 내 기기에만", "간편한 오프라인 가계부"), 내역 화면 윗부분을 둔다.

`FeatureGraphicTest.kt`가 스크린샷과 같은 예시 데이터로 그린다. 내역 화면은 실제 `HomeScreen`을 0.5배로 줄여 넣는다.

## 다시 만들기

기기 없이 JVM에서 Robolectric + Roborazzi로 그린다. 앱 화면 코드가 바뀌면 다시 만든다.

```
gradlew.bat recordRoborazziDebug
```

- 테스트: `app/src/test/java/com/namhs/cashnote/store/`의 `StoreScreenshotTest.kt`(스크린샷), `FeatureGraphicTest.kt`(그래픽 이미지)
- 예시 데이터: 같은 폴더의 `StoreSampleData.kt` (2026년 11월 17일 기준, 기본 카테고리 이름·색)
- 일반 단위 테스트(`testDebugUnitTest`)와 CI에서는 `store` 패키지를 제외한다(`app/build.gradle.kts`). Roborazzi 작업을 실행할 때만 돈다.
- Robolectric은 API 36으로 고정한다. API 37에서는 Espresso가 없어진 `InputManager.getInstance()`를 불러 실패한다.
- 상태 표시줄(시계·배터리)은 그리지 않는다.
