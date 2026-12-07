package com.namhs.cashnote.presentation.component

import androidx.annotation.StringRes
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.PaymentMethod

/** 결제수단의 화면 표시 이름. 홈 목록과 스크린리더가 쓴다 */
@StringRes
fun PaymentMethod.labelRes(): Int = when (this) {
    PaymentMethod.CASH -> R.string.payment_method_cash
    PaymentMethod.CARD -> R.string.payment_method_card
    PaymentMethod.BANK_TRANSFER -> R.string.payment_method_bank_transfer
    PaymentMethod.OTHER -> R.string.payment_method_other
}

/**
 * 입력 화면 선택 버튼에 쓰는 짧은 이름.
 * 버튼 4개가 큰 글꼴에서도 한 줄에 들어가도록 계좌이체만 "계좌"로 줄인다
 */
@StringRes
fun PaymentMethod.buttonLabelRes(): Int = when (this) {
    PaymentMethod.BANK_TRANSFER -> R.string.payment_method_bank_transfer_short
    else -> labelRes()
}
