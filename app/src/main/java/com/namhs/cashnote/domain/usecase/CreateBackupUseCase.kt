package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.BackupFile
import com.namhs.cashnote.domain.repository.BackupRepository
import javax.inject.Inject

/** 지금 데이터로 백업 파일 내용을 만든다 */
class CreateBackupUseCase @Inject constructor(private val repository: BackupRepository) {
    suspend operator fun invoke(): BackupFile = repository.createBackup()
}
