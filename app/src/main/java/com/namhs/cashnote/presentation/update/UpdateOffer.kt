package com.namhs.cashnote.presentation.update

import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * 업데이트 안내를 띄울지 판단하는 데 필요한 정보.
 *
 * Play 타입([AppUpdateInfo])을 그대로 넘기지 않고 이 클래스로 옮겨서, 판단 로직([UpdatePromptPolicy])을
 * Android 의존 없이 테스트할 수 있게 한다.
 *
 * @property isUpdateAvailable Play에 지금 버전보다 새 버전이 있다
 * @property isFlexibleAllowed 유연한(flexible) 업데이트를 쓸 수 있다
 * @property isInProgress 이미 다운로드·설치가 진행 중이거나 끝나 다시 시작만 남았다
 * @property stalenessDays Play가 새 버전을 알게 된 뒤 지난 일수. 모르면 null
 */
data class UpdateOffer(
    val isUpdateAvailable: Boolean,
    val isFlexibleAllowed: Boolean,
    val isInProgress: Boolean,
    val stalenessDays: Int?
)

fun AppUpdateInfo.toUpdateOffer(): UpdateOffer = UpdateOffer(
    isUpdateAvailable = updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE,
    isFlexibleAllowed = isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
    isInProgress = installStatus() in IN_PROGRESS_STATUSES ||
        updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS,
    stalenessDays = clientVersionStalenessDays()
)

private val IN_PROGRESS_STATUSES = setOf(
    InstallStatus.PENDING,
    InstallStatus.DOWNLOADING,
    InstallStatus.DOWNLOADED,
    InstallStatus.INSTALLING
)
