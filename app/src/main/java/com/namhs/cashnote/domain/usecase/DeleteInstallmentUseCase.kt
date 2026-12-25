package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.InstallmentRepository
import javax.inject.Inject

/**
 * 할부와 회차 전체를 삭제한다 (#307).
 * 실행 취소는 지우기 전에 [GetInstallmentUseCase]로 읽어 둔 할부를 [AddInstallmentUseCase]로 다시 추가한다.
 */
class DeleteInstallmentUseCase @Inject constructor(private val repository: InstallmentRepository) {
    suspend operator fun invoke(installmentId: Long) = repository.delete(installmentId)
}
