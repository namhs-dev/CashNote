package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.repository.InstallmentRepository
import javax.inject.Inject

/** 할부 내용과 회차 전체를 바꾼다. 이미 지워진 할부면 아무것도 하지 않고 false를 반환한다 (#307) */
class UpdateInstallmentUseCase @Inject constructor(private val repository: InstallmentRepository) {
    suspend operator fun invoke(installment: InstallmentWithRounds): Boolean =
        repository.replace(installment)
}
