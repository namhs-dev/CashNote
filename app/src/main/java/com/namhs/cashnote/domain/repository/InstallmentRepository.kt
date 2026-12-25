package com.namhs.cashnote.domain.repository

import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.model.Transaction

/**
 * 카드 할부 저장 (#307). 저장·수정·삭제는 모두 할부 전체 단위다.
 *
 * 회차 번호와 할부 id는 [InstallmentWithRounds.rounds]의 순서대로 저장할 때 채우므로,
 * 넘기는 거래의 [Transaction.installment]는 비어 있어도 된다.
 */
interface InstallmentRepository {
    /** 할부와 회차 전체를 조회한다. 없으면 null */
    suspend fun getInstallment(id: Long): InstallmentWithRounds?

    /**
     * 할부와 회차를 추가하고 할부 id를 반환한다.
     * id가 0이면 새 id가 생성되고, 0이 아니면 그 id로 저장한다(삭제 실행 취소 시 사용).
     */
    suspend fun add(installment: InstallmentWithRounds): Long

    /** 할부 내용과 회차 전체를 바꾼다. 이미 지워진 할부면 아무것도 하지 않고 false를 반환한다 */
    suspend fun replace(installment: InstallmentWithRounds): Boolean

    /** 할부와 회차 전체를 지운다 */
    suspend fun delete(installmentId: Long)

    /**
     * 저장된 일반 거래를 할부로 바꾸고 할부 id를 반환한다.
     * 이미 지워진 거래면 아무것도 하지 않고 null을 반환한다
     */
    suspend fun replaceTransactionWithInstallment(
        transactionId: Long,
        installment: InstallmentWithRounds
    ): Long?

    /**
     * 저장된 할부 전체를 일반 거래 하나로 바꾸고 거래 id를 반환한다.
     * 이미 지워진 할부면 아무것도 하지 않고 null을 반환한다
     */
    suspend fun replaceInstallmentWithTransaction(
        installmentId: Long,
        transaction: Transaction
    ): Long?
}
