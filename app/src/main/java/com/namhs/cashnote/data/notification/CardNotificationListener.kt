package com.namhs.cashnote.data.notification

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.namhs.cashnote.domain.model.CardNotification
import com.namhs.cashnote.domain.usecase.ObserveCardNotificationEnabledUseCase
import com.namhs.cashnote.domain.usecase.RecordCardNotificationUseCase
import dagger.hilt.android.AndroidEntryPoint
import java.time.Instant
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 카드 결제 알림을 읽어 기록 대기·취소 안내로 남긴다 (#130).
 *
 * 사용자가 앱에서 자동 입력을 켜고 시스템 설정에서 알림 접근을 허용했을 때만 동작한다. 판정 순서:
 * 1. 자동 입력이 꺼져 있으면 바로 끝낸다
 * 2. 카드사 앱·카카오톡·문자 앱이 아니면 알림 내용을 읽지 않고 버린다
 * 3. 본문을 꺼내 같은 알림이 다시 올라온 것이면 버린다
 * 4. [RecordCardNotificationUseCase]가 판정하고 남긴다
 *
 * 알림 원문은 메모리에서 판정에만 쓰고, 저장하거나 로그·Crashlytics에 남기지 않는다.
 * 그래서 처리 중 오류도 기록하지 않고 그 알림만 건너뛴다
 */
@AndroidEntryPoint
class CardNotificationListener : NotificationListenerService() {
    @Inject
    lateinit var observeCardNotificationEnabled: ObserveCardNotificationEnabledUseCase

    @Inject
    lateinit var recordCardNotification: RecordCardNotificationUseCase

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val recent = RecentNotifications()
    private var settingsJob: Job? = null

    /** 자동 입력 설정. 연결 직후 설정을 읽기 전에는 꺼진 것으로 본다(UseCase도 다시 확인한다) */
    @Volatile
    private var enabled = false

    override fun onListenerConnected() {
        settingsJob?.cancel()
        settingsJob = scope.launch {
            observeCardNotificationEnabled().collect { enabled = it }
        }
    }

    override fun onListenerDisconnected() {
        settingsJob?.cancel()
        enabled = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!enabled) return
        if (!CardNotification.isCandidatePackage(sbn.packageName)) return
        val notification = cardNotificationOf(
            packageName = sbn.packageName,
            notification = sbn.notification,
            postTime = Instant.ofEpochMilli(sbn.postTime)
        ) ?: return
        if (!recent.markIfNew(sbn.key, notification.text)) return

        scope.launch {
            try {
                recordCardNotification(notification)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 예외에 알림 내용이 담길 수 있어 기록하지 않고 이 알림만 건너뛴다
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
