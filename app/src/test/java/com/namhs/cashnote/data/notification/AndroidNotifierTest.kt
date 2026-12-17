package com.namhs.cashnote.data.notification

import android.Manifest
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.namhs.cashnote.domain.model.BudgetLevel
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 앱 잠금 중 알림 본문에서 금액을 빼는지 (#206) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AndroidNotifierTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val notifier = AndroidNotifier(context)

    @Before
    fun setUp() {
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        NotificationChannels.create(context)
    }

    private fun sent(): Notification = shadowOf(manager).allNotifications.single()

    private val Notification.title: String
        get() = extras.getCharSequence(Notification.EXTRA_TITLE).toString()

    private val Notification.text: String
        get() = extras.getCharSequence(Notification.EXTRA_TEXT).toString()

    private fun recorded(id: Long, memo: String) = Transaction(
        id = id,
        amount = 17_000,
        type = TransactionType.EXPENSE,
        categoryId = 1,
        date = LocalDate.of(2026, 12, 15),
        memo = memo,
        createdAt = Instant.parse("2026-12-15T00:00:00Z")
    )

    @Test
    fun budget_showsAmount() {
        notifier.showBudgetAlert(BudgetLevel.WARNING, 100_000, 85_000, hideAmount = false)

        assertEquals("이번 달 예산의 80%를 썼습니다", sent().title)
        assertEquals("지출 85,000원 / 예산 100,000원", sent().text)
    }

    @Test
    fun budget_hidesAmountAndKeepsTitle() {
        notifier.showBudgetAlert(BudgetLevel.WARNING, 100_000, 85_000, hideAmount = true)

        assertEquals("이번 달 예산의 80%를 썼습니다", sent().title)
        assertEquals("눌러서 이번 달 지출을 확인하세요", sent().text)
    }

    @Test
    fun recurringOne_showsAmount() {
        notifier.showRecurringRecorded(listOf(recorded(1, "넷플릭스")), hideAmount = false)

        val text = sent().text
        assertTrue(text, text.startsWith("넷플릭스 "))
        assertTrue(text, text.contains("17,000"))
        assertTrue(text, text.endsWith(" · 12월 15일"))
    }

    @Test
    fun recurringOne_hidesAmount() {
        notifier.showRecurringRecorded(listOf(recorded(1, "넷플릭스")), hideAmount = true)

        assertEquals("넷플릭스 · 12월 15일", sent().text)
        assertFalse(sent().text.contains("17,000"))
    }

    @Test
    fun recurringMany_sameTextEitherWay() {
        val many = listOf(recorded(1, "넷플릭스"), recorded(2, "통신비"))

        notifier.showRecurringRecorded(many, hideAmount = true)

        assertEquals("넷플릭스 외 1건", sent().text)
    }
}
