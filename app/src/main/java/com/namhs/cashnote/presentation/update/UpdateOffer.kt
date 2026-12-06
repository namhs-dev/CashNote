package com.namhs.cashnote.presentation.update

import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * Play가 알려 준 인앱 업데이트 상태.
 *
 * Play 타입([AppUpdateInfo])을 그대로 넘기지 않고 이 클래스로 옮겨서, 판단 로직([UpdatePromptPolicy])을
 * Android 의존 없이 테스트할 수 있게 한다.
 *
 * @property isUpdateAvailable Play에 지금 버전보다 새 버전이 있다
 * @property isFlexibleAllowed 유연한(flexible) 업데이트를 쓸 수 있다
 * @property isImmediateAllowed 즉시(immediate) 업데이트를 쓸 수 있다
 * @property isFlexibleInProgress 유연한 업데이트를 받는 중이거나 다 받아 다시 시작만 남았다
 * @property isImmediateInProgress 즉시 업데이트가 시작된 뒤 앱으로 돌아왔다. 이어서 다시 시작해야 한다
 */
data class UpdateOffer(
    val isUpdateAvailable: Boolean,
    val isFlexibleAllowed: Boolean,
    val isImmediateAllowed: Boolean,
    val isFlexibleInProgress: Boolean,
    val isImmediateInProgress: Boolean
) {
    /** 지금 즉시 업데이트 창을 띄울 수 있다(새로 시작하거나 진행 중인 것을 이어서) */
    val canStartImmediate: Boolean
        get() = isImmediateInProgress || (isUpdateAvailable && isImmediateAllowed)
}

fun AppUpdateInfo.toUpdateOffer(): UpdateOffer = UpdateOffer(
    isUpdateAvailable = updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE,
    isFlexibleAllowed = isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
    isImmediateAllowed = isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
    isFlexibleInProgress = installStatus() in IN_PROGRESS_STATUSES,
    isImmediateInProgress =
        updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
)

private val IN_PROGRESS_STATUSES = setOf(
    InstallStatus.PENDING,
    InstallStatus.DOWNLOADING,
    InstallStatus.DOWNLOADED,
    InstallStatus.INSTALLING
)
