package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.repository.BackupFileRepository
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/** 백업 파일 내용을 파일 선택창에서 고른 위치([uri])에 저장한다. 실패하면 false */
class SaveBackupFileUseCase @Inject constructor(private val repository: BackupFileRepository) {
    suspend operator fun invoke(uri: String, content: String): Boolean = try {
        repository.write(uri, content)
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        false
    }
}
