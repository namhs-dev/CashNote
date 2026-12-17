package com.namhs.cashnote.data.repository.mapper

import com.namhs.cashnote.data.local.entity.CardCancelNoticeEntity
import com.namhs.cashnote.data.local.entity.CardPaymentPendingEntity
import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PendingCardPayment

// 카드 결제 알림 대기·취소 안내 변환 (#130). 카드사·출처는 enum 이름으로 저장한다

/** 카드사가 없는 결제 대기는 만들지 않으므로 저장할 때는 항상 이름이 있다 */
fun PendingCardPayment.toEntity(): CardPaymentPendingEntity = CardPaymentPendingEntity(
    id = id,
    cardCompany = requireNotNull(company) { "카드사 없는 결제 대기는 저장하지 않는다" }.name,
    amount = amount,
    postedAt = postedAt,
    source = requireNotNull(source) { "출처 없는 결제 대기는 저장하지 않는다" }.name
)

/** 모르는 카드사·출처 이름(앞으로 항목을 뺀 경우)은 null로 읽는다 */
fun CardPaymentPendingEntity.toDomain(): PendingCardPayment = PendingCardPayment(
    id = id,
    company = CardCompany.entries.firstOrNull { it.name == cardCompany },
    amount = amount,
    postedAt = postedAt,
    source = CardNotificationSource.entries.firstOrNull { it.name == source }
)

fun CardCancelNotice.toEntity(): CardCancelNoticeEntity =
    CardCancelNoticeEntity(id = id, amount = amount, postedAt = postedAt)

fun CardCancelNoticeEntity.toDomain(): CardCancelNotice =
    CardCancelNotice(id = id, amount = amount, postedAt = postedAt)
