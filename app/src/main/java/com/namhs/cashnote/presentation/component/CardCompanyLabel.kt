package com.namhs.cashnote.presentation.component

import androidx.annotation.StringRes
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.CardCompany

/** 카드사의 화면 표시 이름 (#130). 저장값은 enum 이름이라 이름을 바꿔도 기존 대기가 깨지지 않는다 */
@StringRes
fun CardCompany.labelRes(): Int = when (this) {
    CardCompany.SAMSUNG -> R.string.card_company_samsung
    CardCompany.SHINHAN -> R.string.card_company_shinhan
    CardCompany.HYUNDAI -> R.string.card_company_hyundai
    CardCompany.KB -> R.string.card_company_kb
    CardCompany.LOTTE -> R.string.card_company_lotte
    CardCompany.WOORI -> R.string.card_company_woori
    CardCompany.HANA -> R.string.card_company_hana
    CardCompany.BC -> R.string.card_company_bc
    CardCompany.NH -> R.string.card_company_nh
}
