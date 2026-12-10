package com.namhs.cashnote.testing

import com.namhs.cashnote.domain.model.BackupFile
import com.namhs.cashnote.domain.model.RestoreBackupResult
import com.namhs.cashnote.domain.repository.BackupRepository

/**
 * 정해 둔 결과를 돌려주는 가짜 백업 Repository.
 *
 * 실제 복원이 쓰는 설정은 테스트에서 FakeSettingsRepository에 미리 넣어 흉내 낸다.
 */
class FakeBackupRepository(
    var backupFile: BackupFile = BackupFile("pocketjangbu-backup-2026-12-11.json", "{}"),
    var restoreResult: RestoreBackupResult = RestoreBackupResult.Restored(0, 0)
) : BackupRepository {
    /** [restoreBackup]에 넘어온 내용 */
    val restoredContents = mutableListOf<String>()

    override suspend fun createBackup(): BackupFile = backupFile

    override suspend fun restoreBackup(content: String): RestoreBackupResult {
        restoredContents += content
        return restoreResult
    }
}
