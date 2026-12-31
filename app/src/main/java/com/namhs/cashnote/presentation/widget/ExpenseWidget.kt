package com.namhs.cashnote.presentation.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.components.CircleIconButton
import androidx.glance.appwidget.components.FilledButton
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.component.formatAmount
import com.namhs.cashnote.presentation.navigation.AppLaunchIntents
import com.namhs.cashnote.presentation.navigation.AppLaunchTarget
import com.namhs.cashnote.presentation.theme.DarkColorScheme
import com.namhs.cashnote.presentation.theme.LightColorScheme
import com.namhs.cashnote.presentation.theme.MainButton
import com.namhs.cashnote.presentation.theme.OnMainButton
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first

/**
 * 이번 달 지출과 남은 예산을 보여 주는 홈 화면 위젯 (#113).
 *
 * 위젯을 누르면 앱 첫 화면, [+ 추가]는 새 내역 입력 화면을 연다. 둘 다 MainActivity를 거치므로
 * 앱 잠금(#150)이 켜져 있으면 잠금 화면을 먼저 보인다.
 * 앱 잠금 중에는 금액을 읽지 않고 "잠금 중"만 보인다. 잠금을 읽지 못해도 숨긴다.
 * 위젯이 떠 있지 않을 때의 변경은 [ExpenseWidgetRefresher]가 updateAll로 다시 그린다
 */
class ExpenseWidget : GlanceAppWidget() {
    // 크기에 맞춰 버튼과 글자를 정하려고 실제 크기를 받는다 (#316)
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            ExpenseWidgetEntryPoint::class.java
        )
        // 위젯이 떠 있는 동안 updateAll은 이 함수를 다시 부르지 않으므로, 화면 안에서 값을 계속 구독한다
        val states = entryPoint.expenseWidgetStateSource().observe()
            // 읽기에 실패하면 마지막으로 그린 값을 둔다
            .catch { }
        val initial = states.first()
        provideContent {
            val state by states.collectAsState(initial)
            GlanceTheme(colors = ExpenseWidgetColors) { ExpenseWidgetContent(state) }
        }
    }
}

/** 앱과 같은 초록 팔레트. 앱이 동적 색상을 쓰지 않으므로 위젯도 쓰지 않는다. 라이트·다크는 시스템을 따른다 */
private val ExpenseWidgetColors = ColorProviders(light = LightColorScheme, dark = DarkColorScheme)

/** 왼쪽에 "12월 지출"·금액·예산, 오른쪽에 [+ 추가]. 폭이 좁으면 [+]만 보인다 */
@Composable
fun ExpenseWidgetContent(state: ExpenseWidgetState) {
    val context = LocalContext.current
    val amountText = if (state.isAmountHidden) {
        context.getString(R.string.widget_locked)
    } else {
        context.getString(R.string.widget_amount, formatAmount(state.expense))
    }
    val monthText = context.getString(R.string.widget_expense_month, state.month.monthValue)
    val budgetText = budgetText(context, state.budget)
    val layout = expenseWidgetLayout(
        widgetSize = LocalSize.current,
        amountText = amountText,
        monthText = monthText,
        budgetText = budgetText,
        addText = context.getString(R.string.widget_add),
        measurer = widgetTextMeasurer(context)
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            // Android 12 이상은 cornerRadius로, 그 아래는 둥근 배경 그림으로 모서리를 둥글게 한다
            .cornerRadius(16.dp)
            .background(ImageProvider(R.drawable.widget_background))
            .clickable(actionStartActivity(AppLaunchIntents.createHome(context)))
            .padding(horizontal = WIDGET_HORIZONTAL_PADDING, vertical = WIDGET_VERTICAL_PADDING)
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = monthText,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurfaceVariant,
                    fontSize = layout.monthFontSize.sp
                ),
                maxLines = 1
            )
            Text(
                text = amountText,
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = layout.amountFontSize.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            if (budgetText != null) {
                Text(
                    text = budgetText,
                    style = TextStyle(
                        color = if (state.budget is WidgetBudget.Exceeded) {
                            GlanceTheme.colors.error
                        } else {
                            GlanceTheme.colors.onSurfaceVariant
                        },
                        fontSize = layout.budgetFontSize.sp
                    ),
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = GlanceModifier.width(WIDGET_BUTTON_GAP))
        AddButton(isCompact = layout.isCompact)
    }
}

/** 새 내역 입력을 여는 버튼. 모양이 달라도 화면 읽기는 "내역 추가"로 읽는다 */
@Composable
private fun AddButton(isCompact: Boolean) {
    val context = LocalContext.current
    val description = context.getString(R.string.action_add_transaction)
    val onClick = actionStartActivity(
        AppLaunchIntents.create(context, AppLaunchTarget.NEW_TRANSACTION)
    )
    // 앱 안의 주요 버튼처럼 라이트·다크 모두 진한 초록에 흰 글자를 쓴다 (#342)
    val containerColor = ColorProvider(MainButton)
    val contentColor = ColorProvider(OnMainButton)
    if (isCompact) {
        CircleIconButton(
            imageProvider = ImageProvider(R.drawable.ic_add),
            contentDescription = description,
            onClick = onClick,
            backgroundColor = containerColor,
            contentColor = contentColor
        )
    } else {
        FilledButton(
            text = context.getString(R.string.widget_add),
            onClick = onClick,
            icon = ImageProvider(R.drawable.ic_add),
            colors = ButtonDefaults.buttonColors(containerColor, contentColor),
            maxLines = 1,
            modifier = GlanceModifier.semantics { contentDescription = description }
        )
    }
}

/** 남은 예산이나 초과 금액. 예산이 없으면 null */
private fun budgetText(context: Context, budget: WidgetBudget): String? = when (budget) {
    WidgetBudget.None -> null

    is WidgetBudget.Remaining ->
        context.getString(R.string.widget_budget_remaining, formatAmount(budget.amount))

    is WidgetBudget.Exceeded ->
        context.getString(R.string.widget_budget_exceeded, formatAmount(budget.amount))
}
