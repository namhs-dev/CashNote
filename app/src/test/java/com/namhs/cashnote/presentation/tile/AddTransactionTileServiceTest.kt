package com.namhs.cashnote.presentation.tile

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 타일을 눌렀을 때 Android 버전에 맞는 방식으로 여는지 */
@RunWith(RobolectricTestRunner::class)
class AddTransactionTileServiceTest {
    @Test
    @Config(sdk = [33])
    fun android13_opensWithIntent() {
        assertFalse(AddTransactionTileService.opensWithPendingIntent())
    }

    @Test
    @Config(sdk = [34])
    fun android14_opensWithPendingIntent() {
        // Intent 버전은 targetSdk 34 이상에서 예외가 난다
        assertTrue(AddTransactionTileService.opensWithPendingIntent())
    }

    @Test
    @Config(sdk = [36])
    fun latest_opensWithPendingIntent() {
        assertTrue(AddTransactionTileService.opensWithPendingIntent())
    }
}
