package com.namhs.cashnote.presentation.widget

import android.app.Application
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.testing.unit.hasStartActivityClickAction
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.testing.unit.hasContentDescription
import androidx.glance.testing.unit.hasText
import androidx.test.core.app.ApplicationProvider
import com.namhs.cashnote.presentation.navigation.AppLaunchIntents
import com.namhs.cashnote.presentation.navigation.AppLaunchTarget
import java.time.YearMonth
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 위젯 화면의 문구와 누르면 여는 화면 (#113) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExpenseWidgetContentTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val december = YearMonth.of(2026, 12)

    // Robolectric이 글꼴을 처음 불러올 때 오래 걸려 Glance 테스트의 제한 시간(2초)을 넘는다. 시작 전에 불러 둔다
    @Before
    fun loadFonts() {
        widgetTextMeasurer(context).measure("12월", 20, true)
    }

    private fun render(budget: WidgetBudget, assertions: WidgetAssertions.() -> Unit) =
        runGlanceAppWidgetUnitTest {
            setContext(context)
            provideComposable {
                GlanceTheme {
                    ExpenseWidgetContent(ExpenseWidgetState(december, 352_000, budget))
                }
            }
            WidgetAssertions(
                exists = { onNode(hasText(it)).assertExists() },
                missing = { onNode(hasText(it)).assertDoesNotExist() }
            ).assertions()
        }

    /** [render] 안에서 글자가 있는지·없는지 확인한다 */
    private class WidgetAssertions(val exists: (String) -> Unit, val missing: (String) -> Unit)

    @Test
    fun noBudget_showsMonthAndExpenseOnly() = render(WidgetBudget.None) {
        exists("12월 지출")
        exists("352,000원")
        missing("남은 예산")
        missing("초과")
    }

    @Test
    fun underBudget_showsRemaining() = render(WidgetBudget.Remaining(148_000)) {
        exists("남은 예산 148,000원")
    }

    @Test
    fun overBudget_showsExceeded() = render(WidgetBudget.Exceeded(12_000)) {
        exists("예산 12,000원 초과")
        missing("남은 예산")
    }

    @Test
    fun hidden_showsLockedWithoutAmountButKeepsAdd() = runGlanceAppWidgetUnitTest {
        setContext(context)
        provideComposable {
            GlanceTheme { ExpenseWidgetContent(hiddenExpenseWidgetState(december)) }
        }

        onNode(hasText("12월 지출")).assertExists()
        onNode(hasText("잠금 중")).assertExists()
        onNode(hasText("원")).assertDoesNotExist()
        onNode(hasText("예산")).assertDoesNotExist()
        onNode(
            hasStartActivityClickAction(
                AppLaunchIntents.create(context, AppLaunchTarget.NEW_TRANSACTION)
            )
        ).assertExists()
    }

    @Test
    fun clicks_openHomeAndNewTransaction() = runGlanceAppWidgetUnitTest {
        setContext(context)
        provideComposable {
            GlanceTheme {
                ExpenseWidgetContent(ExpenseWidgetState(december, 0, WidgetBudget.None))
            }
        }

        onNode(hasStartActivityClickAction(AppLaunchIntents.createHome(context))).assertExists()
        onNode(
            hasStartActivityClickAction(
                AppLaunchIntents.create(context, AppLaunchTarget.NEW_TRANSACTION)
            )
        ).assertExists()
        // 버튼 글자는 "추가"지만 화면 읽기는 무엇을 추가하는지 읽는다
        onNode(hasContentDescription("내역 추가")).assertExists()
        onNode(hasText("추가")).assertExists()
    }

    @Test
    fun narrow_showsIconOnlyButKeepsDescriptionAndAction() = runGlanceAppWidgetUnitTest {
        setContext(context)
        setAppWidgetSize(DpSize(221.dp, 60.dp))
        provideComposable {
            GlanceTheme {
                ExpenseWidgetContent(ExpenseWidgetState(december, 0, WidgetBudget.None))
            }
        }

        onNode(hasText("추가")).assertDoesNotExist()
        onNode(hasContentDescription("내역 추가")).assertExists()
        onNode(
            hasStartActivityClickAction(
                AppLaunchIntents.create(context, AppLaunchTarget.NEW_TRANSACTION)
            )
        ).assertExists()
    }
}
