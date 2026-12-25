package com.namhs.cashnote.presentation.component

import android.os.Build
import android.view.HapticFeedbackConstants

/*
 * View.performHapticFeedback()에 넘길 진동 종류 (#302).
 * 낮은 버전에서 Compose·androidx가 대신 쓰는 CONTEXT_CLICK과 CLOCK_TICK은 갤럭시 S8(Android 9)에서
 * 울리지 않는다. 그래서 그 용도의 진동이 없는 버전에서는 S8에서도 울리는 VIRTUAL_KEY로 대신한다
 */

/** 끌기 시작, 밀어서 삭제처럼 동작이 확정되는 지점을 넘을 때 */
fun thresholdActivateHaptic(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
    } else {
        HapticFeedbackConstants.VIRTUAL_KEY
    }

/** 확정되는 지점을 넘었다가 되돌아올 때 */
fun thresholdDeactivateHaptic(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE
    } else {
        HapticFeedbackConstants.VIRTUAL_KEY
    }

/** 끄는 동안 자리가 한 칸 바뀔 때 */
fun segmentFrequentTickHaptic(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
    } else {
        HapticFeedbackConstants.VIRTUAL_KEY
    }

/** 끌던 것을 놓을 때. GESTURE_END는 Android 11부터 있다 */
fun gestureEndHaptic(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
    HapticFeedbackConstants.GESTURE_END
} else {
    HapticFeedbackConstants.VIRTUAL_KEY
}
