package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.RestoreBackupResult
import com.namhs.cashnote.domain.repository.BackupRepository
import com.namhs.cashnote.domain.repository.ReminderScheduler
import com.namhs.cashnote.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 백업 파일 내용으로 기존 데이터를 바꾼다.
 *
 * 복원하면 기록 알림 설정(켜짐·시각)도 바뀌므로 예약을 그 설정에 맞춘다.
 * 예약에는 알림 권한이 필요 없고, 권한이 없으면 알림을 보낼 때 건너뛴다(AndroidNotifier).
 * 권한 요청·안내는 화면에서 한다.
 */
class RestoreBackupUseCase @Inject constructor(
    private val backupRepository: BackupRepository,
    private val settingsRepository: SettingsRepository,
    private val reminderScheduler: ReminderScheduler
) {
    suspend operator fun invoke(content: String): RestoreBackupResult {
        val result = backupRepository.restoreBackup(content)
        if (result is RestoreBackupResult.Restored) {
            val settings = settingsRepository.observeNotificationSettings().first()
            // 시각이 바뀌었을 수 있어 ensureScheduled가 아니라 새로 예약한다
            if (settings.reminderEnabled) {
                reminderScheduler.schedule(settings.reminderTime)
            } else {
                reminderScheduler.cancel()
            }
        }
        return result
    }
}
