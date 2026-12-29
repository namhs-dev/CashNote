package com.namhs.cashnote.presentation.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.paddingFromBaseline
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset

/**
 * 금액이 바뀌면 바뀐 자리의 숫자가 굴러가는 글자 (#224). 홈 요약 카드와 통계 총 지출이 쓴다.
 *
 * - [text]를 글자별 자리로 나눠 그리고, 바뀐 자리만 움직인다. 쉼표·부호·"원"처럼 그대로인 글자는 가만히 있다.
 * - 자리는 오른쪽 끝부터 맞춘다. 999원 → 1,000원이어도 일의 자리끼리 맞물린다.
 * - 자릿수가 늘면 새 자리가 빈칸에서 굴러 들어오고, 줄면 남는 자리가 굴러 나가며 폭이 줄어든다.
 * - [amount]가 커지면 새 글자가 아래에서 올라오고, 작아지면 위에서 내려온다.
 * - 처음 그릴 때는 굴리지 않는다.
 * - 스크린리더는 글자 조각 대신 [text] 전체를 한 번만 읽는다.
 *
 * @param text 화면에 보일 금액 문구. 예: "+3,000,000원"
 * @param amount 굴러가는 방향을 정할 금액
 */
@Composable
fun RollingAmountText(
    text: String,
    amount: Long,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified
) {
    // 화면에 그린 뒤의 기록. 상태가 아니라 다시 그리게 하지 않는다
    val record = remember { RollingRecord(maxLength = text.length, previousAmount = amount) }
    // 줄어든 자리도 굴러 나갈 때까지 남겨 두려고, 지금까지 가장 길었던 자릿수만큼 자리를 둔다
    val slotCount = maxOf(text.length, record.maxLength)
    val hasAppeared = record.hasAppeared
    val previousAmount = record.previousAmount
    // 숫자와 한글은 글꼴이 달라 따로 그리면 기준선이 어긋난다. 가장 낮은 기준선에 모두 맞춘다 (#328)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val baseline = remember(text, style, measurer, density) {
        val lowest = text.toSet().maxOfOrNull {
            measurer.measure(it.toString(), style, density = density).firstBaseline
        }
        with(density) { (lowest ?: 0f).toDp() }
    }

    Row(modifier = modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }) {
        for (position in slotCount downTo 1) {
            // position: 오른쪽 끝에서 몇 번째 자리인지. key로 써서 자릿수가 달라져도 같은 자리끼리 이어지게 한다
            key(position) {
                RollingSlot(
                    char = text.getOrNull(text.length - position),
                    amount = amount,
                    previousAmount = previousAmount,
                    // 처음 그린 뒤에 새로 생긴 자리는 빈칸에서 굴러 들어온다
                    startsEmpty = hasAppeared,
                    baseline = baseline,
                    style = style,
                    color = color
                )
            }
        }
    }

    SideEffect {
        record.maxLength = slotCount
        record.previousAmount = amount
        record.hasAppeared = true
    }
}

// 한 자리. char가 null이면 빈칸(폭 0)
@Composable
private fun RollingSlot(
    char: Char?,
    amount: Long,
    previousAmount: Long,
    startsEmpty: Boolean,
    baseline: Dp,
    style: TextStyle,
    color: Color
) {
    val target = RollingChar(char, amount)
    val state = remember {
        MutableTransitionState(if (startsEmpty) RollingChar(null, previousAmount) else target)
    }
    state.targetState = target
    rememberTransition(state, label = "RollingAmountSlot").AnimatedContent(
        transitionSpec = { rollTransform(rollsUp = targetState.amount >= initialState.amount) },
        contentKey = { it.char }
    ) { slot ->
        Text(
            text = slot.char?.toString().orEmpty(),
            modifier = Modifier.paddingFromBaseline(top = baseline),
            style = style,
            color = color
        )
    }
}

// 한 자리의 글자와, 그 글자가 속한 금액(방향을 정할 때 쓴다)
private data class RollingChar(val char: Char?, val amount: Long)

private class RollingRecord(var maxLength: Int, var previousAmount: Long) {
    var hasAppeared = false
}

// rollsUp이면 새 글자가 아래에서 올라오고 이전 글자는 위로 빠진다. 글자 칸 밖으로 나간 부분은 잘라 낸다
private fun rollTransform(rollsUp: Boolean): ContentTransform {
    val slideSpec = tween<IntOffset>(ROLL_DURATION_MILLIS)
    val fadeSpec = tween<Float>(ROLL_DURATION_MILLIS)
    val enter = slideInVertically(slideSpec) { height -> if (rollsUp) height else -height } +
        fadeIn(fadeSpec)
    val exit = slideOutVertically(slideSpec) { height -> if (rollsUp) -height else height } +
        fadeOut(fadeSpec)
    return ContentTransform(
        targetContentEnter = enter,
        initialContentExit = exit,
        sizeTransform = SizeTransform(clip = true)
    )
}

private const val ROLL_DURATION_MILLIS = 300
