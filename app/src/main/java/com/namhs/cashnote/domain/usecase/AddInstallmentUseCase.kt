package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.repository.InstallmentRepository
import javax.inject.Inject

/** 할부와 회차 전체를 추가하고 저장된 할부 id를 반환한다 (#307) */
class AddInstallmentUseCase @Inject constructor(private val repository: InstallmentRepository) {
    suspend operator fun invoke(installment: InstallmentWithRounds): Long =
        repository.add(installment)
}
