package com.namhs.cashnote.testing

import com.namhs.cashnote.domain.model.BackupFile
import com.namhs.cashnote.domain.model.InspectBackupResult
import com.namhs.cashnote.domain.model.RestoreBackupResult
import com.namhs.cashnote.domain.repository.BackupRepository
import kotlinx.coroutines.CompletableDeferred

/**
 * 정해 둔 결과를 돌려주는 가짜 백업 Repository.
 *
 * 실제 복원이 쓰는 설정은 테스트에서 FakeSettingsRepository에 미리 넣어 흉내 낸다.
 */
class FakeBackupRepository(
    var backupFile: BackupFile = BackupFile("pocketjangbu-backup-2026-12-11.json", "{}"),
    var inspectResult: InspectBackupResult = InspectBackupResult.NotBackupFile,
    var restoreResult: RestoreBackupResult = RestoreBackupResult.Restored(0, 0)
) : BackupRepository {
    /** [createBackup] 호출 횟수 */
    var createCount = 0
        private set

    /** [inspectBackup]에 넘어온 내용 */
    val inspectedContents = mutableListOf<String>()

    /** [restoreBackup]에 넘어온 내용 */
    val restoredContents = mutableListOf<String>()

    /** 있으면 복원이 이 값이 완료될 때까지 멈춘다. 복원 중 상태를 확인할 때 쓴다 */
    var restoreGate: CompletableDeferred<Unit>? = null

    override suspend fun createBackup(): BackupFile {
        createCount++
        return backupFile
    }

    override suspend fun inspectBackup(content: String): InspectBackupResult {
        inspectedContents += content
        return inspectResult
    }

    override suspend fun restoreBackup(content: String): RestoreBackupResult {
        restoredContents += content
        restoreGate?.await()
        return restoreResult
    }
}
