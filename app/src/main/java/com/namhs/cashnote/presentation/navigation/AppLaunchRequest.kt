package com.namhs.cashnote.presentation.navigation

import java.time.LocalDate

/**
 * 앱 밖에서 열 화면과 그 화면에 넘길 값 (#104).
 *
 * Intent로는 숫자 id와 날짜만 받는다. 받은 id가 가리키는 데이터가 없으면 각 화면이 빈 화면이나 안내로 처리한다.
 *
 * @property transactionId [AppLaunchTarget.EDIT_TRANSACTION]에서 수정할 거래 id
 * @property recurringId [AppLaunchTarget.RECORD_RECURRING]에서 입력 화면을 채울 반복 거래 id
 * @property dueDate [AppLaunchTarget.RECORD_RECURRING]의 결제일. 입력 화면의 날짜가 된다
 */
data class AppLaunchRequest(
    val target: AppLaunchTarget,
    val transactionId: Long = 0,
    val recurringId: Long = 0,
    val dueDate: LocalDate? = null
) {
    companion object {
        /**
         * Intent의 action과 extra 값으로 열 화면을 정한다. 열 화면이 없으면 null.
         *
         * - 거래 수정인데 거래 id가 없으면 열지 않는다.
         * - 반복 거래 기록인데 반복 거래 id나 결제일이 없으면 빈 입력 화면을 연다.
         *
         * @param dueDateEpochDay 결제일(1970-01-01부터의 일 수). 없으면 null
         */
        fun from(
            action: String?,
            launchedFromHistory: Boolean,
            transactionId: Long = 0,
            recurringId: Long = 0,
            dueDateEpochDay: Long? = null
        ): AppLaunchRequest? {
            val target = AppLaunchTarget.fromAction(action, launchedFromHistory) ?: return null
            return when (target) {
                AppLaunchTarget.EDIT_TRANSACTION ->
                    if (transactionId > 0) {
                        AppLaunchRequest(target, transactionId = transactionId)
                    } else {
                        null
                    }

                AppLaunchTarget.RECORD_RECURRING ->
                    if (recurringId > 0 && dueDateEpochDay != null) {
                        AppLaunchRequest(
                            target,
                            recurringId = recurringId,
                            dueDate = LocalDate.ofEpochDay(dueDateEpochDay)
                        )
                    } else {
                        AppLaunchRequest(AppLaunchTarget.NEW_TRANSACTION)
                    }

                else -> AppLaunchRequest(target)
            }
        }
    }
}
