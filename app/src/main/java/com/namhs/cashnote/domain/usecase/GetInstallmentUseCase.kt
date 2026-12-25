package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.repository.InstallmentRepository
import javax.inject.Inject

/** id로 할부와 회차 전체를 조회한다. 없으면 null (#307) */
class GetInstallmentUseCase @Inject constructor(private val repository: InstallmentRepository) {
    suspend operator fun invoke(id: Long): InstallmentWithRounds? = repository.getInstallment(id)
}
