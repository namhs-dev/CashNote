package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.BudgetRepository
import com.namhs.cashnote.domain.repository.TransactionRepository
import javax.inject.Inject

/**
 * 이미 앱을 쓰던 사용자인지 판단한다. 거래가 1건 이상 있거나 예산을 설정한 적이 있으면 기존 사용자다.
 *
 * 새 설치인지 예전 버전에서 업데이트했는지 구분할 저장값이 없을 때 쓴다
 * (첫 실행 안내 #100, 업데이트 후 바뀐 점 안내 #151).
 * 기본 카테고리는 새 설치에도 들어 있고 환율은 자동으로 받아 오므로 근거로 쓰지 않는다.
 * 자동 백업으로 복원한 기기도 데이터가 있으므로 기존 사용자로 본다.
 */
class IsExistingUserUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val budgetRepository: BudgetRepository
) {
    suspend operator fun invoke(): Boolean =
        transactionRepository.hasAny() || budgetRepository.hasAny()
}
