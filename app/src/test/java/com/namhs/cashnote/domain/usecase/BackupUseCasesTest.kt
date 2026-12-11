package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.BackupFile
import com.namhs.cashnote.domain.model.BackupSummary
import com.namhs.cashnote.domain.model.InspectBackupResult
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.ReadBackupFileResult
import com.namhs.cashnote.domain.model.RestoreBackupResult
import com.namhs.cashnote.testing.FakeBackupFileRepository
import com.namhs.cashnote.testing.FakeBackupRepository
import com.namhs.cashnote.testing.FakeReminderScheduler
import com.namhs.cashnote.testing.FakeSettingsRepository
import java.io.IOException
import java.time.Instant
import java.time.LocalTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupUseCasesTest {
    private val backupRepository = FakeBackupRepository()
    private val settingsRepository = FakeSettingsRepository()
    private val scheduler = FakeReminderScheduler()

    private val restoreBackup =
        RestoreBackupUseCase(backupRepository, settingsRepository, scheduler)

    @Test
    fun createBackup_returnsRepositoryFile() = runTest {
        val file = BackupFile("pocketjangbu-backup-2026-12-11.json", "{\"app\":\"pocketjangbu\"}")
        backupRepository.backupFile = file

        assertEquals(file, CreateBackupUseCase(backupRepository)())
    }

    @Test
    fun inspectBackup_returnsRepositoryResult() = runTest {
        val valid = InspectBackupResult.Valid(
            BackupSummary(Instant.parse("2026-12-10T12:00:00Z"), 120, 11)
        )
        backupRepository.inspectResult = valid

        assertEquals(valid, InspectBackupUseCase(backupRepository)("backup"))
        assertEquals(listOf("backup"), backupRepository.inspectedContents)
    }

    @Test
    fun saveBackupFile_writesContent() = runTest {
        val files = FakeBackupFileRepository()

        val saved = SaveBackupFileUseCase(files)("content://drive/1", "{}")

        assertTrue(saved)
        assertEquals(mapOf("content://drive/1" to "{}"), files.files)
    }

    @Test
    fun saveBackupFile_failure_returnsFalse() = runTest {
        val files = FakeBackupFileRepository().apply { writeFailure = IOException("disk") }

        assertFalse(SaveBackupFileUseCase(files)("content://drive/1", "{}"))
    }

    @Test
    fun readBackupFile_returnsRepositoryResult() = runTest {
        val files = FakeBackupFileRepository()
        files.files["content://drive/1"] = "{}"
        val read = ReadBackupFileUseCase(files)

        assertEquals(ReadBackupFileResult.Success("{}"), read("content://drive/1"))
        files.readResult = ReadBackupFileResult.TooLarge
        assertEquals(ReadBackupFileResult.TooLarge, read("content://drive/1"))
    }

    @Test
    fun restored_reminderOn_schedulesAtRestoredTime() = runTest {
        // 복원이 기록 알림을 22:30으로 켠 상태로 설정을 바꿨다
        settingsRepository.notificationSettings.value =
            NotificationSettings(reminderEnabled = true, reminderTime = LocalTime.of(22, 30))
        backupRepository.restoreResult = RestoreBackupResult.Restored(3, 2)

        val result = restoreBackup("backup")

        assertEquals(RestoreBackupResult.Restored(3, 2), result)
        assertEquals(listOf("backup"), backupRepository.restoredContents)
        assertEquals(listOf("schedule 22:30"), scheduler.calls)
    }

    @Test
    fun restored_reminderOff_cancelsSchedule() = runTest {
        // 이 기기에서는 알림을 켜 두었지만 백업은 꺼진 상태였다
        scheduler.schedule(LocalTime.of(21, 0))
        scheduler.calls.clear()
        settingsRepository.notificationSettings.value =
            NotificationSettings(reminderEnabled = false)

        restoreBackup("backup")

        assertEquals(listOf("cancel"), scheduler.calls)
        assertEquals(null, scheduler.scheduledTime)
    }

    @Test
    fun notRestored_keepsSchedule() = runTest {
        settingsRepository.notificationSettings.value =
            NotificationSettings(reminderEnabled = true, reminderTime = LocalTime.of(21, 0))

        listOf(
            RestoreBackupResult.NotBackupFile,
            RestoreBackupResult.NewerFormat,
            RestoreBackupResult.InvalidData,
            RestoreBackupResult.Failed
        ).forEach { failure ->
            backupRepository.restoreResult = failure

            assertEquals(failure, restoreBackup("backup"))
        }
        assertEquals(emptyList<String>(), scheduler.calls)
    }
}
