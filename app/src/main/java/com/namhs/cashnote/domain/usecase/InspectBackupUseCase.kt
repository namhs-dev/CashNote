package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.InspectBackupResult
import com.namhs.cashnote.domain.repository.BackupRepository
import javax.inject.Inject

/** 백업 파일 내용을 데이터를 바꾸지 않고 검증해, 복원 확인에 보여 줄 요약을 만든다 */
class InspectBackupUseCase @Inject constructor(private val repository: BackupRepository) {
    suspend operator fun invoke(content: String): InspectBackupResult =
        repository.inspectBackup(content)
}
