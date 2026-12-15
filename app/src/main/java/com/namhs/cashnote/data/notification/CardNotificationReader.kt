package com.namhs.cashnote.data.notification

import android.app.Notification
import androidx.core.app.NotificationCompat
import com.namhs.cashnote.domain.model.CardNotification
import java.time.Instant

/**
 * 시스템 알림을 판정 모델로 바꾼다 (#130). 판정할 필요가 없는 알림은 null.
 *
 * - 그룹 요약·진행 중 알림은 결제 알림이 아니므로 내용을 읽지 않는다
 * - 본문: 카카오톡·문자 앱처럼 대화 모양(MessagingStyle)이면 마지막(가장 최근) 메시지를 쓴다.
 *   쌓인 알림의 EXTRA_TEXT는 요약이거나 이전 메시지일 수 있다.
 *   대화 모양이 아니면 펼친 본문(EXTRA_BIG_TEXT)을, 없으면 EXTRA_TEXT를 쓴다. 긴 문자는 EXTRA_TEXT가 잘린다
 * - 시각: 메시지 자체의 시각을 쓴다. 대화 모양이면 그 메시지의 시각, 아니면 알림의 when, 둘 다 없으면
 *   알림이 올라온 시각([postTime])이다. 기기를 다시 켜 알림이 다시 올라와도 메시지 시각은 그대로라
 *   이미 처리한 메시지인지 가릴 수 있다. 올라온 시각은 다시 올라올 때마다 바뀌어 거르지 못한다
 */
internal fun cardNotificationOf(
    packageName: String,
    notification: Notification,
    postTime: Instant
): CardNotification? {
    val flags = notification.flags
    if (flags and Notification.FLAG_GROUP_SUMMARY != 0) return null
    if (flags and Notification.FLAG_ONGOING_EVENT != 0) return null

    val extras = notification.extras
    val message = NotificationCompat.MessagingStyle
        .extractMessagingStyleFromNotification(notification)
        ?.messages
        ?.lastOrNull()
    val text = message?.text
        ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
        ?: extras.getCharSequence(Notification.EXTRA_TEXT)
    val messageTime = message?.timestamp?.takeIf { it > 0 }
        ?: notification.`when`.takeIf { it > 0 }
    return CardNotification(
        packageName = packageName,
        title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
        text = text?.toString(),
        postedAt = messageTime?.let(Instant::ofEpochMilli) ?: postTime
    )
}

/**
 * 최근에 처리한 알림 (#130). 같은 알림이 내용 그대로 다시 올라오면(재게시) 한 번만 처리한다.
 *
 * 카카오톡·문자 앱은 대화방마다 같은 key로 새 메시지를 올리므로 key만으로는 거르지 않고, key와 본문 해시가
 * 둘 다 같을 때만 다시 온 것으로 본다. 메모리에만 [capacity]개 두고 원문은 들고 있지 않는다.
 * 앱 프로세스가 다시 시작되면 비지만, 그때는 RecordCardNotificationUseCase가 저장한 마지막 처리 시각으로 거른다.
 * 이 기록은 메시지 시각이 없어 올라온 시각을 쓰는 알림(시각으로는 못 거름)을 거르고, 같은 실행 중 다시 올라온
 * 알림을 저장소를 읽기 전에 버린다
 */
internal class RecentNotifications(private val capacity: Int = DEFAULT_CAPACITY) {
    private val seen = LinkedHashSet<Pair<String, Int>>()

    /** 처음 보는 (key, 본문)이면 기억하고 true, 이미 처리했으면 false */
    @Synchronized
    fun markIfNew(key: String, text: String?): Boolean {
        val entry = key to (text?.hashCode() ?: 0)
        if (entry in seen) return false
        seen += entry
        if (seen.size > capacity) seen.remove(seen.first())
        return true
    }

    private companion object {
        const val DEFAULT_CAPACITY = 50
    }
}
