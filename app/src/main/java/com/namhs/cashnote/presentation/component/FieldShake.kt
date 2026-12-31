package com.namhs.cashnote.presentation.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.runtime.Stable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

/** 저장하지 못했을 때 오류가 난 칸을 흔든다 (#363). 칸에는 [shakeOnError]를 붙인다 */
@Stable
class FieldShakeState {
    private val fields = mutableListOf<ShakeNode>()
    private val offset = Animatable(0f)

    /** 지금 옆으로 밀린 거리(dp) */
    val offsetDp: Float
        get() = offset.value

    /**
     * 오류가 난 첫 칸이 보이게 스크롤한 뒤 오류가 난 칸을 모두 흔든다.
     * 시스템에서 애니메이션을 껐으면 스크롤만 한다
     */
    suspend fun shake() {
        val first = awaitFirstError() ?: return
        first.scrollIntoView()
        offset.animateTo(
            targetValue = 0f,
            animationSpec = keyframes {
                durationMillis = SHAKE_MILLIS
                -SHAKE_DP at SHAKE_MILLIS / 8
                SHAKE_DP at SHAKE_MILLIS * 3 / 8
                -SHAKE_DP / 2 at SHAKE_MILLIS * 5 / 8
                SHAKE_DP / 2 at SHAKE_MILLIS * 7 / 8
            }
        )
    }

    // 오류 상태가 화면에 그려지기 전에 불릴 수 있어 몇 프레임 기다린다
    private suspend fun awaitFirstError(): ShakeNode? {
        repeat(MAX_WAIT_FRAMES) {
            withFrameNanos {}
            fields.filter { it.isError }.minByOrNull { it.top }?.let { return it }
        }
        return null
    }

    internal fun add(field: ShakeNode) {
        fields += field
    }

    internal fun remove(field: ShakeNode) {
        fields -= field
    }
}

/** [isError]일 때만 [state]를 따라 흔들린다 */
internal fun Modifier.shakeOnError(state: FieldShakeState, isError: Boolean): Modifier =
    this then ShakeElement(state, isError)

private data class ShakeElement(val state: FieldShakeState, val isError: Boolean) :
    ModifierNodeElement<ShakeNode>() {
    override fun create() = ShakeNode(state, isError)

    override fun update(node: ShakeNode) {
        node.update(state, isError)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "shakeOnError"
        properties["isError"] = isError
    }
}

internal class ShakeNode(private var state: FieldShakeState, var isError: Boolean) :
    Modifier.Node(),
    LayoutModifierNode {
    val top: Float
        get() = requireLayoutCoordinates().positionInRoot().y

    override fun onAttach() {
        state.add(this)
    }

    override fun onDetach() {
        state.remove(this)
    }

    fun update(state: FieldShakeState, isError: Boolean) {
        this.state.remove(this)
        this.state = state
        this.isError = isError
        state.add(this)
    }

    /** 칸 아래의 오류 문구까지 보이도록 위아래로 조금 더 넓게 보여 준다 */
    suspend fun scrollIntoView() {
        val margin = with(requireDensity()) { SCROLL_MARGIN.toPx() }
        bringIntoView {
            val size = requireLayoutCoordinates().size.toSize()
            Rect(0f, -margin, size.width, size.height + margin)
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            // 여기서 읽으면 흔들리는 동안 다시 컴포지션하거나 재지 않는다
            placeable.placeWithLayer(0, 0) {
                translationX = if (isError) state.offsetDp.dp.toPx() else 0f
            }
        }
    }
}

private const val SHAKE_MILLIS = 400
private const val SHAKE_DP = 8f
private const val MAX_WAIT_FRAMES = 10
private val SCROLL_MARGIN = 24.dp
