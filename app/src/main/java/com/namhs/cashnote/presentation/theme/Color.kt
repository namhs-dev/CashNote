package com.namhs.cashnote.presentation.theme

import androidx.compose.ui.graphics.Color

// 브랜드 색 (초록 계열) - 라이트
val GreenPrimaryLight = Color(0xFF1B6B5A)
val GreenOnPrimaryLight = Color(0xFFFFFFFF)
val GreenPrimaryContainerLight = Color(0xFFA6F2DC)
val GreenOnPrimaryContainerLight = Color(0xFF002019)

// 브랜드 색 (초록 계열) - 다크
val GreenPrimaryDark = Color(0xFF8AD6C0)
val GreenOnPrimaryDark = Color(0xFF00382D)
val GreenPrimaryContainerDark = Color(0xFF005142)
val GreenOnPrimaryContainerDark = Color(0xFFA6F2DC)

// 화면에서 가장 중요한 버튼 (내역 추가, 저장 등). 라이트·다크가 같은 값을 쓴다 (#342).
// 다크 테마의 primary는 어두운 배경 위 글자용 밝은 민트라 버튼에 쓰면 연하게 보인다
val MainButton = Color(0xFF1B6B5A)
val OnMainButton = Color(0xFFFFFFFF)

// 보조 색
val SecondaryLight = Color(0xFF4B635B)
val SecondaryDark = Color(0xFFB2CCC2)
val TertiaryLight = Color(0xFF416277)
val TertiaryDark = Color(0xFFA9CBE3)

// 보조 색 컨테이너
val SecondaryContainerLight = Color(0xFFCDE8DD)
val OnSecondaryContainerLight = Color(0xFF07201A)
val OnSecondaryDark = Color(0xFF1D352E)
val SecondaryContainerDark = Color(0xFF344C44)
val OnSecondaryContainerDark = Color(0xFFCDE8DD)

val TertiaryContainerLight = Color(0xFFC5E7FF)
val OnTertiaryContainerLight = Color(0xFF001E2D)
val OnTertiaryDark = Color(0xFF0F3447)
val TertiaryContainerDark = Color(0xFF284A5E)
val OnTertiaryContainerDark = Color(0xFFC5E7FF)

// 배경·표면
val BackgroundLight = Color(0xFFF7FAF8)
val OnBackgroundLight = Color(0xFF171D1B)
val BackgroundDark = Color(0xFF0F1513)
val OnBackgroundDark = Color(0xFFDEE4E1)

// 표면 변형·외곽선 - 라이트
val SurfaceVariantLight = Color(0xFFDBE5E0)
val OnSurfaceVariantLight = Color(0xFF3F4945)
val OutlineLight = Color(0xFF6F7975)
val OutlineVariantLight = Color(0xFFBFC9C4)

// 표면 변형·외곽선 - 다크
val SurfaceVariantDark = Color(0xFF3F4945)
val OnSurfaceVariantDark = Color(0xFFBFC9C4)
val OutlineDark = Color(0xFF89938F)
val OutlineVariantDark = Color(0xFF3F4945)

// 표면 컨테이너 (하단 바, 카드, 다이얼로그 등) - 라이트. 낮음 → 높음 순으로 진해진다
val SurfaceDimLight = Color(0xFFD6DBD8)
val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = Color(0xFFF1F4F2)
val SurfaceContainerLight = Color(0xFFEBEFEC)
val SurfaceContainerHighLight = Color(0xFFE5E9E6)
val SurfaceContainerHighestLight = Color(0xFFE0E3E1)

// 표면 컨테이너 - 다크. 낮음 → 높음 순으로 밝아진다
val SurfaceBrightDark = Color(0xFF353B39)
val SurfaceContainerLowestDark = Color(0xFF0A0F0E)
val SurfaceContainerLowDark = Color(0xFF171D1B)
val SurfaceContainerDark = Color(0xFF1B2120)
val SurfaceContainerHighDark = Color(0xFF252B2A)
val SurfaceContainerHighestDark = Color(0xFF303634)

// 반전 색 (스낵바 등)
val InverseSurfaceLight = Color(0xFF2C3130)
val InverseOnSurfaceLight = Color(0xFFEEF2EF)
val InverseSurfaceDark = Color(0xFFDEE4E1)
val InverseOnSurfaceDark = Color(0xFF2C3130)

// 수입·지출 강조색. 금액·예산 문구에 글자색으로 쓰므로 라이트·다크의 모든 표면(카드 포함)에서
// WCAG AA 일반 글자 기준 4.5:1 이상이어야 한다 (ColorContrastTest가 검사한다)
val IncomeLight = Color(0xFF1A57BE)
val IncomeDark = Color(0xFF9DBBFF)
val ExpenseLight = Color(0xFFB71C1C)
val ExpenseDark = Color(0xFFFF9C94)
val WarningLight = Color(0xFF8A5300)
val WarningDark = Color(0xFFFFC266)

// 홈 요약 카드 (#328). 왼쪽 위에서 오른쪽 아래로 진해지는 초록 바탕과 그 위의 글자색.
// 글자색은 바탕의 가장 밝은 곳에서도 4.5:1 이상이어야 한다 (ColorContrastTest가 검사한다)
val SummaryCardStartLight = Color(0xFF1B6B5A)
val SummaryCardEndLight = Color(0xFF124D40)
val SummaryCardStartDark = Color(0xFF005142)
val SummaryCardEndDark = Color(0xFF003D31)
val SummaryCardContent = Color(0xFFFFFFFF)
val SummaryCardAccent = Color(0xFFA6F2DC)
val SummaryCardWarning = Color(0xFFFFD58A)
val SummaryCardExceeded = Color(0xFFFFD0CA)
val SummaryCardTrack = Color(0x26FFFFFF)
