package com.namhs.cashnote.presentation.navigation

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLaunchRequestTest {
    private val dueDate = LocalDate.of(2026, 12, 20)

    @Test
    fun simpleTargets_haveNoValues() {
        assertEquals(
            AppLaunchRequest(AppLaunchTarget.NEW_TRANSACTION),
            AppLaunchRequest.from(AppLaunchTarget.NEW_TRANSACTION.action, false)
        )
        assertEquals(
            AppLaunchRequest(AppLaunchTarget.STATISTICS),
            AppLaunchRequest.from(AppLaunchTarget.STATISTICS.action, false)
        )
    }

    @Test
    fun editTransaction_withId() {
        assertEquals(
            AppLaunchRequest(AppLaunchTarget.EDIT_TRANSACTION, transactionId = 42),
            AppLaunchRequest.from(
                "com.namhs.cashnote.action.EDIT_TRANSACTION",
                launchedFromHistory = false,
                transactionId = 42
            )
        )
    }

    @Test
    fun editTransaction_withoutId_isNull() {
        assertNull(AppLaunchRequest.from(AppLaunchTarget.EDIT_TRANSACTION.action, false))
    }

    @Test
    fun recordRecurring_withIdAndDueDate() {
        assertEquals(
            AppLaunchRequest(AppLaunchTarget.RECORD_RECURRING, recurringId = 9, dueDate = dueDate),
            AppLaunchRequest.from(
                "com.namhs.cashnote.action.RECORD_RECURRING",
                launchedFromHistory = false,
                recurringId = 9,
                dueDateEpochDay = dueDate.toEpochDay()
            )
        )
    }

    @Test
    fun recordRecurring_missingValues_opensBlankInput() {
        val blank = AppLaunchRequest(AppLaunchTarget.NEW_TRANSACTION)

        assertEquals(
            blank,
            AppLaunchRequest.from(AppLaunchTarget.RECORD_RECURRING.action, false, recurringId = 9)
        )
        assertEquals(
            blank,
            AppLaunchRequest.from(
                AppLaunchTarget.RECORD_RECURRING.action,
                false,
                dueDateEpochDay = dueDate.toEpochDay()
            )
        )
    }

    @Test
    fun launchedFromHistoryOrUnknown_isNull() {
        assertNull(
            AppLaunchRequest.from(
                AppLaunchTarget.EDIT_TRANSACTION.action,
                launchedFromHistory = true,
                transactionId = 42
            )
        )
        assertNull(AppLaunchRequest.from("android.intent.action.MAIN", false))
    }
}
