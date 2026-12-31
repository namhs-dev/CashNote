package com.namhs.cashnote.presentation.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.BudgetLevel
import com.namhs.cashnote.domain.model.BudgetStatus
import com.namhs.cashnote.presentation.component.formatAmount
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import com.namhs.cashnote.presentation.theme.SummaryCardColors
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * 요약 카드 안의 예산 영역. 예산이 없으면 설정 버튼만 보인다.
 * 예산이 있으면 사용률 막대와 경고 문구를 보여 주고, 누르면 예산을 바꿀 수 있다.
 */
@Composable
internal fun BudgetSection(
    budget: BudgetStatus?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardColors = CashNoteTheme.colors.summaryCard
    if (budget == null) {
        TextButton(
            onClick = onClick,
            modifier = modifier,
            // 카드의 다른 줄과 왼쪽 끝을 맞춘다
            contentPadding = PaddingValues(vertical = 8.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = cardColors.accent)
        ) {
            Text(stringResource(R.string.home_budget_set))
        }
        return
    }

    // 80%·100%를 넘으면 색과 안내 문구가 막대가 차오르는 동안 함께 바뀐다 (#281).
    // 단계는 대개 거래 입력 화면에서 바뀌므로, 막대처럼 마지막 단계를 저장해 두고 돌아오면 거기서부터 바꾼다.
    // 처음 열 때는 저장값이 없어 바로 그 색으로 보인다
    var lastLevel by rememberSaveable { mutableStateOf(budget.level) }
    val levelState = remember { MutableTransitionState(lastLevel) }
    LaunchedEffect(budget.level) {
        lastLevel = budget.level
        levelState.targetState = budget.level
    }
    val levelTransition = rememberTransition(levelState, label = "budgetLevel")
    val color by levelTransition.animateColor(
        transitionSpec = { tween(durationMillis = BUDGET_ANIMATION_MILLIS) },
        label = "budgetColor"
    ) { it.color(cardColors) }
    val formatted = remember(budget.budget) { formatAmount(budget.budget) }
    val percent = (budget.usageRatio * 100).roundToInt()
    // clickable이 자식 의미를 하나로 묶어 "예산 500,000원, 70% 사용, …" 버튼으로 읽힌다
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(R.string.home_budget_edit),
                role = Role.Button,
                onClick = onClick
            )
            // [예산 설정] 버튼은 터치 영역까지 48dp라, 예산을 정한 뒤에도 카드 높이가 그대로이게 맞춘다 (#353)
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.Center
    ) {
        // 줄 사이는 6dp. 문구가 없을 때 빈 칸 몫의 간격이 생기지 않게 spacedBy 대신 직접 띄운다
        // 글꼴이 커서 한 줄에 안 들어가면 사용률이 통째로 다음 줄로 내려간다
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.home_budget_amount, formatted),
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = stringResource(R.string.home_budget_usage, percent),
                style = MaterialTheme.typography.bodyMedium,
                color = color
            )
        }
        Spacer(Modifier.height(LINE_SPACING))
        // 100%를 넘으면 막대는 가득 찬 채로 두고 초과는 문구로 알린다.
        // 값이 바뀌면 부드럽게 차오른다 (#226).
        // 거래를 추가하는 동안 홈은 컴포지션에서 빠지므로, 마지막 목표값을 저장해 두고 돌아오면 거기서부터 채운다.
        // 중간값이 아니라 목표값을 저장해, 차오르는 도중에 떠나도 돌아오면 마지막 목표값에서 시작한다.
        // 처음 열 때는 저장값이 없어 차오르지 않는다
        val target = budget.usageRatio.coerceIn(0f, 1f)
        var lastTarget by rememberSaveable { mutableFloatStateOf(target) }
        val progress = remember { Animatable(lastTarget) }
        LaunchedEffect(target) {
            lastTarget = target
            progress.animateTo(target, tween(durationMillis = BUDGET_ANIMATION_MILLIS))
        }
        LinearProgressIndicator(
            progress = { progress.value },
            modifier = Modifier
                .fillMaxWidth()
                .height(BAR_HEIGHT),
            color = color,
            trackColor = cardColors.track,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
        // 문구는 페이드로 바뀌고, 생기거나 없어질 때 카드 높이도 부드럽게 늘고 준다
        levelTransition.AnimatedContent(
            transitionSpec = {
                fadeIn(tween(BUDGET_ANIMATION_MILLIS)) togetherWith
                    fadeOut(tween(BUDGET_ANIMATION_MILLIS / 2))
            }
        ) { level ->
            val messageRes = when (level) {
                BudgetLevel.NORMAL -> null
                BudgetLevel.WARNING -> R.string.home_budget_warning
                BudgetLevel.EXCEEDED -> R.string.home_budget_exceeded
            }
            if (messageRes != null) {
                Text(
                    text = stringResource(messageRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = color,
                    modifier = Modifier.padding(top = LINE_SPACING)
                )
            }
        }
    }
}

// 막대가 차오르는 시간. 색·문구도 같은 시간에 바뀐다
private const val BUDGET_ANIMATION_MILLIS = 600

private val LINE_SPACING = 6.dp
private val BAR_HEIGHT = 6.dp

private fun BudgetLevel.color(colors: SummaryCardColors): Color = when (this) {
    BudgetLevel.NORMAL -> colors.accent
    BudgetLevel.WARNING -> colors.warning
    BudgetLevel.EXCEEDED -> colors.exceeded
}

/**
 * 월 예산 입력 다이얼로그. 입력 중인 글자는 다이얼로그 안에서만 들고 있다가 저장할 때 넘긴다.
 * 빈 값으로 저장하면 [month]부터 예산을 없앤다.
 */
@Composable
internal fun BudgetDialog(
    month: YearMonth,
    currentBudget: Long?,
    onSave: (input: String) -> Unit,
    onDismiss: () -> Unit
) {
    var input by rememberSaveable { mutableStateOf(currentBudget?.toString().orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_budget_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(
                        R.string.home_budget_dialog_applies_from,
                        month.year,
                        month.monthValue
                    )
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { value -> input = value.filter { it.isDigit() }.take(12) },
                    label = { Text(stringResource(R.string.home_budget_dialog_title)) },
                    suffix = { Text(stringResource(R.string.transaction_amount_suffix)) },
                    supportingText = { Text(stringResource(R.string.home_budget_dialog_hint)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(input) }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
