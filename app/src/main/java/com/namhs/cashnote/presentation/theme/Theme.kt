package com.namhs.cashnote.presentation.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// 색 대비 테스트(ColorContrastTest)가 실제 값을 검사하도록 internal로 둔다
internal val LightColorScheme = lightColorScheme(
    primary = GreenPrimaryLight,
    onPrimary = GreenOnPrimaryLight,
    primaryContainer = GreenPrimaryContainerLight,
    onPrimaryContainer = GreenOnPrimaryContainerLight,
    inversePrimary = GreenPrimaryDark,
    secondary = SecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = BackgroundLight,
    onSurface = OnBackgroundLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    inverseSurface = InverseSurfaceLight,
    inverseOnSurface = InverseOnSurfaceLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    surfaceBright = BackgroundLight,
    surfaceDim = SurfaceDimLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight
)

internal val DarkColorScheme = darkColorScheme(
    primary = GreenPrimaryDark,
    onPrimary = GreenOnPrimaryDark,
    primaryContainer = GreenPrimaryContainerDark,
    onPrimaryContainer = GreenOnPrimaryContainerDark,
    inversePrimary = GreenPrimaryLight,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = BackgroundDark,
    onSurface = OnBackgroundDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    inverseSurface = InverseSurfaceDark,
    inverseOnSurface = InverseOnSurfaceDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    surfaceBright = SurfaceBrightDark,
    surfaceDim = BackgroundDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark
)

/** 홈 요약 카드의 색. 바탕이 라이트·다크 모두 진한 초록이라 화면의 다른 색과 따로 둔다 (#328) */
@Immutable
data class SummaryCardColors(
    /** 그라데이션의 왼쪽 위. 바탕에서 가장 밝은 곳이다 */
    val containerStart: Color,
    /** 그라데이션의 오른쪽 아래 */
    val containerEnd: Color,
    val content: Color = SummaryCardContent,
    /** 수입 금액, 예산 사용률과 막대, 예산 설정 버튼 */
    val accent: Color = SummaryCardAccent,
    /** 예산 80% 이상 */
    val warning: Color = SummaryCardWarning,
    /** 예산 100% 초과 */
    val exceeded: Color = SummaryCardExceeded,
    /** 예산 막대의 빈 부분 */
    val track: Color = SummaryCardTrack
)

/** Material3 ColorScheme에 없는 CashNote 전용 색 */
@Immutable
data class CashNoteColors(
    val income: Color,
    val expense: Color,
    /** 예산 80% 이상 같은 주의 표시. 100% 초과는 colorScheme.error를 쓴다 */
    val warning: Color,
    val summaryCard: SummaryCardColors,
    /** 화면에서 가장 중요한 버튼의 배경. 어두운 배경 위 글자색으로는 쓰지 않는다 */
    val mainButton: Color = MainButton,
    val onMainButton: Color = OnMainButton
)

internal val LightCashNoteColors =
    CashNoteColors(
        income = IncomeLight,
        expense = ExpenseLight,
        warning = WarningLight,
        summaryCard = SummaryCardColors(
            containerStart = SummaryCardStartLight,
            containerEnd = SummaryCardEndLight
        )
    )

internal val DarkCashNoteColors =
    CashNoteColors(
        income = IncomeDark,
        expense = ExpenseDark,
        warning = WarningDark,
        summaryCard = SummaryCardColors(
            containerStart = SummaryCardStartDark,
            containerEnd = SummaryCardEndDark
        )
    )

private val LocalCashNoteColors = staticCompositionLocalOf { LightCashNoteColors }

@Composable
fun CashNoteTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // 브랜드 색을 일관되게 보여주기 위해 기본값은 끈다 (Android 12+에서만 동작)
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme

        else -> LightColorScheme
    }
    val cashNoteColors = if (darkTheme) DarkCashNoteColors else LightCashNoteColors

    CompositionLocalProvider(LocalCashNoteColors provides cashNoteColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}

/** 사용 예: `CashNoteTheme.colors.income` */
object CashNoteTheme {
    val colors: CashNoteColors
        @Composable
        @ReadOnlyComposable
        get() = LocalCashNoteColors.current
}
