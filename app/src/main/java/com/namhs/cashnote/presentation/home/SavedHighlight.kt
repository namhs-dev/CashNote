package com.namhs.cashnote.presentation.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatorMutex
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay

/** 방금 저장한 내역의 배경을 잠깐 밝히는 효과 (#332) */
@Stable
class SavedHighlight {
    /** 강조하고 있는 거래. 없으면 null */
    var transactionId by mutableStateOf<Long?>(null)
        private set

    private val strength = Animatable(0f)
    private val mutex = MutatorMutex()

    /** [id]의 줄을 밝혔다가 사라지게 한다. 이미 강조하던 줄이 있으면 그만두고 새로 시작한다 */
    suspend fun show(id: Long) {
        mutex.mutate {
            try {
                strength.snapTo(0f)
                transactionId = id
                strength.animateTo(1f, tween(FADE_IN_MILLIS))
                // delay는 기기에서 애니메이션을 꺼도 그대로라, 그때도 강조가 잠깐 보인다
                delay(HOLD_MILLIS)
                strength.animateTo(0f, tween(FADE_OUT_MILLIS))
            } finally {
                transactionId = null
            }
        }
    }

    /** [id]의 줄이면 배경 위에 [color]를 지금 세기만큼 칠한다 */
    fun Modifier.savedHighlight(id: Long, color: Color): Modifier {
        if (transactionId != id) return this
        return drawBehind { drawRect(color, alpha = strength.value) }
    }

    private companion object {
        const val FADE_IN_MILLIS = 200
        const val HOLD_MILLIS = 500L
        const val FADE_OUT_MILLIS = 900
    }
}
