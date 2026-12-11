package com.namhs.cashnote.presentation.component

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.ComponentActivity
import androidx.browser.customtabs.CustomTabsIntent
import androidx.browser.customtabs.CustomTabsService
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import com.namhs.cashnote.presentation.theme.DarkColorScheme
import com.namhs.cashnote.presentation.theme.LightColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** 웹 페이지를 여는 브라우저 고르기와 대체 경로 (#115) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WebPageTest {
    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val packageManager = shadowOf(application.packageManager)

    private val url = "https://namhs-dev.github.io/CashNote/faq"

    @Before
    fun setUp() {
        // 열 수 있는 화면이 없으면 실제 기기처럼 ActivityNotFoundException을 던지게 한다
        shadowOf(application).checkActivities(true)
    }

    /**
     * 브라우저를 설치한다. [supportsCustomTabs]면 Custom Tabs 서비스를 둔다.
     * [handlesWebLinks]가 false면 웹 주소 열기 화면을 두지 않는다. Robolectric은 웹 주소를 여는 앱이
     * 둘 이상이면 기본 앱을 정하지 않으므로, 기본 브라우저를 하나로 정할 때 쓴다
     */
    private fun installBrowser(
        packageName: String,
        supportsCustomTabs: Boolean,
        handlesWebLinks: Boolean = true
    ) {
        if (handlesWebLinks) {
            val activity = ComponentName(packageName, "$packageName.BrowserActivity")
            packageManager.addActivityIfNotPresent(activity)
            packageManager.addIntentFilterForActivity(
                activity,
                IntentFilter(Intent.ACTION_VIEW).apply {
                    addCategory(Intent.CATEGORY_DEFAULT)
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    addDataScheme("http")
                    addDataScheme("https")
                }
            )
        }
        if (supportsCustomTabs) {
            val service = ComponentName(packageName, "$packageName.CustomTabsService")
            packageManager.addServiceIfNotPresent(service)
            packageManager.addIntentFilterForService(
                service,
                IntentFilter(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION)
            )
        }
    }

    // 앱에서는 설정 화면(Activity)에서 연다
    private fun open(): Pair<Boolean, Intent?> {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val opened = openWebPage(activity, CustomTabsIntent.Builder().build(), url)
        return opened to shadowOf(activity).nextStartedActivity
    }

    @Test
    fun defaultBrowserSupportsCustomTabs_usesIt() {
        // Chrome을 먼저 설치해 지원 브라우저 목록 맨 앞에 둔다. 그래도 기본 브라우저를 먼저 고른다
        installBrowser("com.android.chrome", supportsCustomTabs = true, handlesWebLinks = false)
        installBrowser("com.sec.android.app.sbrowser", supportsCustomTabs = true)

        val (opened, intent) = open()

        assertTrue(opened)
        assertEquals("com.sec.android.app.sbrowser", intent?.`package`)
        assertEquals(url, intent?.dataString)
    }

    @Test
    fun defaultBrowserWithoutCustomTabs_usesOtherSupportingBrowser() {
        // S8처럼 기본 브라우저가 네이버 앱이고 Chrome만 Custom Tabs를 지원한다
        installBrowser("com.nhn.android.search", supportsCustomTabs = false)
        installBrowser("com.android.chrome", supportsCustomTabs = true)

        val (opened, intent) = open()

        assertTrue(opened)
        assertEquals("com.android.chrome", intent?.`package`)
    }

    @Test
    fun noCustomTabsBrowser_opensWithDefaultBrowser() {
        installBrowser("com.nhn.android.search", supportsCustomTabs = false)

        val (opened, intent) = open()

        assertTrue(opened)
        // 패키지를 정하지 않아 기본 브라우저가 일반 웹 페이지 열기로 처리한다
        assertNull(intent?.`package`)
        assertEquals(url, intent?.dataString)
    }

    // 툴바 색

    @Test
    fun customTabsIntent_appDark_forcesDarkAndPassesBothColors() {
        // 앱 다크 + 시스템 라이트(S8처럼 시스템 다크 모드가 없는 기기)에서도 다크를 쓴다
        val intent = customTabsIntent(isDarkTheme = true).intent

        assertEquals(
            CustomTabsIntent.COLOR_SCHEME_DARK,
            intent.getIntExtra(CustomTabsIntent.EXTRA_COLOR_SCHEME, -1)
        )
        assertEquals(
            DarkColorScheme.surface.toArgb(),
            CustomTabsIntent.getColorSchemeParams(intent, CustomTabsIntent.COLOR_SCHEME_DARK)
                .toolbarColor
        )
        assertEquals(
            LightColorScheme.surface.toArgb(),
            CustomTabsIntent.getColorSchemeParams(intent, CustomTabsIntent.COLOR_SCHEME_LIGHT)
                .toolbarColor
        )
    }

    @Test
    fun customTabsIntent_appLight_forcesLight() {
        val intent = customTabsIntent(isDarkTheme = false).intent

        assertEquals(
            CustomTabsIntent.COLOR_SCHEME_LIGHT,
            intent.getIntExtra(CustomTabsIntent.EXTRA_COLOR_SCHEME, -1)
        )
        assertEquals(
            LightColorScheme.surface.toArgb(),
            CustomTabsIntent.getColorSchemeParams(intent, CustomTabsIntent.COLOR_SCHEME_LIGHT)
                .toolbarColor
        )
    }

    @Test
    fun noBrowser_returnsFalse() {
        val (opened, intent) = open()

        // 설정 화면이 스낵바로 주소를 알려 준다
        assertFalse(opened)
        assertNull(intent)
    }
}
