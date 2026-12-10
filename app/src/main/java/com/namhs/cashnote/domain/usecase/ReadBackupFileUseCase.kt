package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.ReadBackupFileResult
import com.namhs.cashnote.domain.repository.BackupFileRepository
import javax.inject.Inject

/** 파일 선택창에서 고른 백업 파일([uri])을 읽는다 */
class ReadBackupFileUseCase @Inject constructor(private val repository: BackupFileRepository) {
    suspend operator fun invoke(uri: String): ReadBackupFileResult = repository.read(uri)
}
