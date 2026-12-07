package com.namhs.cashnote.presentation.shortcut

import android.content.Intent
import androidx.core.content.pm.ShortcutManagerCompat
import com.namhs.cashnote.MainActivity
import com.namhs.cashnote.presentation.navigation.AppLaunchTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppShortcutsTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun newTransactionShortcut_opensNewTransaction() {
        val shortcut = AppShortcuts.newTransactionShortcut(context)

        assertEquals("new_transaction", shortcut.id)
        assertEquals("내역 추가", shortcut.shortLabel)
        assertEquals(AppLaunchTarget.NEW_TRANSACTION.action, shortcut.intent.action)
        assertEquals(MainActivity::class.java.name, shortcut.intent.component?.className)
    }

    @Test
    fun newTransactionShortcut_opensOnTopOfCurrentScreen() {
        // CLEAR_TASK가 없어야 앱이 켜져 있을 때 수정하던 화면이 닫히지 않는다
        val flags = AppShortcuts.newTransactionShortcut(context).intent.flags

        assertEquals(0, flags and Intent.FLAG_ACTIVITY_CLEAR_TASK)
        assertTrue(flags and Intent.FLAG_ACTIVITY_SINGLE_TOP != 0)
    }

    @Test
    fun register_twice_keepsOneShortcut() {
        AppShortcuts.register(context)
        AppShortcuts.register(context)

        val ids = ShortcutManagerCompat
            .getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_DYNAMIC)
            .map { it.id }
        assertEquals(listOf("new_transaction"), ids)
    }
}
