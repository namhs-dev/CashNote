package com.namhs.cashnote.data.repository.mapper

import com.namhs.cashnote.data.local.entity.InstallmentEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity
import com.namhs.cashnote.domain.model.Installment
import com.namhs.cashnote.domain.model.InstallmentWithRounds

// 할부 Entity ↔ Domain 변환 (#307)

fun InstallmentEntity.toDomain(): Installment = Installment(
    id = id,
    totalAmount = totalAmount,
    months = months,
    interestRate = interestRate,
    firstDate = firstDate,
    createdAt = createdAt
)

fun Installment.toEntity(): InstallmentEntity = InstallmentEntity(
    id = id,
    totalAmount = totalAmount,
    months = months,
    interestRate = interestRate,
    firstDate = firstDate,
    createdAt = createdAt
)

/** 회차 거래에 순서대로 1부터 회차 번호를 붙인다. 할부 id는 DAO가 저장하면서 채운다 */
fun InstallmentWithRounds.toRoundEntities(): List<TransactionEntity> =
    rounds.mapIndexed { index, transaction ->
        transaction.toEntity().copy(
            installmentId = installment.id,
            installmentRound = index + 1
        )
    }
