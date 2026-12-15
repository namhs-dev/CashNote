package com.namhs.cashnote.data.notification

import android.app.Application
import android.app.Notification
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.test.core.app.ApplicationProvider
import com.namhs.cashnote.domain.model.CardNotification
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// 실제 문구가 아닌 가짜 샘플. 1.3 내부 테스트에서 실제 알림으로 확인 필요

/** 시스템 알림에서 판정할 제목·본문을 꺼내고, 같은 알림의 재게시를 거른다 (#130) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CardNotificationReaderTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val postTime = Instant.parse("2026-12-15T03:40:00Z")
    private val messageTime = Instant.parse("2026-12-15T03:34:00Z")

    private fun builder() =
        NotificationCompat.Builder(context, "test").setSmallIcon(android.R.drawable.ic_dialog_info)

    private fun read(notification: Notification) =
        cardNotificationOf(CardNotification.KAKAO_TALK_PACKAGE, notification, postTime)

    @Test
    fun messagingStyle_usesLatestMessage() {
        val channel = Person.Builder().setName("삼성카드").build()
        val notification = builder()
            .setContentTitle("삼성카드")
            .setContentText("새 메시지 2개")
            .setStyle(
                NotificationCompat.MessagingStyle(Person.Builder().setName("나").build())
                    .addMessage(
                        "금액: 8,000원 일시불",
                        messageTime.minusSeconds(60).toEpochMilli(),
                        channel
                    )
                    .addMessage("금액: 12,000원 일시불", messageTime.toEpochMilli(), channel)
            )
            .build()

        val result = read(notification)

        assertEquals("삼성카드", result?.title)
        assertEquals("금액: 12,000원 일시불", result?.text)
        // 마지막 메시지의 시각. 알림이 다시 올라와도 그대로다
        assertEquals(messageTime, result?.postedAt)
    }

    @Test
    fun bigText_preferredOverText() {
        val notification = builder()
            .setContentTitle("15888900")
            .setContentText("[Web발신] 삼성0000승인 김*수…")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("[Web발신]\n삼성0000승인 김*수\n12,000원 일시불\n12/15 12:34 가나다식당")
            )
            .build()

        assertEquals(
            "[Web발신]\n삼성0000승인 김*수\n12,000원 일시불\n12/15 12:34 가나다식당",
            read(notification)?.text
        )
    }

    @Test
    fun plainText_used() {
        val notification = builder().setContentTitle("결제 알림").setContentText("45,000원 승인").build()

        assertEquals("45,000원 승인", read(notification)?.text)
    }

    @Test
    fun notMessagingStyle_usesWhen() {
        val notification = builder()
            .setContentText("45,000원 승인")
            .setWhen(messageTime.toEpochMilli())
            .build()

        assertEquals(messageTime, read(notification)?.postedAt)
    }

    @Test
    fun noMessageTimeOrWhen_usesPostTime() {
        val notification = builder().setContentText("45,000원 승인").setWhen(0).build()

        assertEquals(postTime, read(notification)?.postedAt)
    }

    @Test
    fun groupSummaryOrOngoing_isNotRead() {
        assertNull(
            read(builder().setContentText("12,000원").setGroup("g").setGroupSummary(true).build())
        )
        assertNull(read(builder().setContentText("12,000원").setOngoing(true).build()))
    }

    @Test
    fun recent_ignoresSameKeyAndTextOnly() {
        val recent = RecentNotifications()

        assertTrue(recent.markIfNew("k", "금액: 12,000원"))
        // 같은 알림이 내용 그대로 다시 올라옴
        assertFalse(recent.markIfNew("k", "금액: 12,000원"))
        // 같은 대화방(key)에 새 메시지
        assertTrue(recent.markIfNew("k", "금액: 8,000원"))
        // 다른 알림의 같은 내용
        assertTrue(recent.markIfNew("other", "금액: 12,000원"))
    }

    @Test
    fun recent_forgetsOldestBeyondCapacity() {
        val recent = RecentNotifications(capacity = 2)
        recent.markIfNew("a", "1")
        recent.markIfNew("b", "2")
        recent.markIfNew("c", "3")

        assertTrue(recent.markIfNew("a", "1"))
        assertFalse(recent.markIfNew("c", "3"))
    }

    @Test
    fun candidatePackages() {
        assertTrue(CardNotification.isCandidatePackage("com.kakao.talk"))
        assertTrue(CardNotification.isCandidatePackage("com.google.android.apps.messaging"))
        assertTrue(CardNotification.isCandidatePackage("kr.co.samsungcard.mpocket"))
        assertFalse(CardNotification.isCandidatePackage("com.example.shopping"))
    }
}
