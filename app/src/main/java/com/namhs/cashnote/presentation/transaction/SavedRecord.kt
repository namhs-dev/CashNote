package com.namhs.cashnote.presentation.transaction

import java.io.Serializable
import java.time.LocalDate

/**
 * 입력 화면이 방금 저장한 내역. 홈이 어느 줄인지 찾을 수 있게 돌려준다 (#332).
 * 내비게이션의 SavedStateHandle에 담기도록 [Serializable]로 둔다
 *
 * @param id 거래 id. [isInstallment]면 할부 id (회차 거래의 id는 저장할 때 알려 주지 않는다)
 * @param date 거래 날짜. 할부면 첫 회차 날짜
 */
data class SavedRecord(val id: Long, val date: LocalDate, val isInstallment: Boolean = false) :
    Serializable {
    private companion object {
        private const val serialVersionUID = 1L
    }
}
