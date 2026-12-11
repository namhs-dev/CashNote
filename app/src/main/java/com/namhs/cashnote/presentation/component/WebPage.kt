package com.namhs.cashnote.presentation.component

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.browser.customtabs.CustomTabsService
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.namhs.cashnote.presentation.theme.DarkColorScheme
import com.namhs.cashnote.presentation.theme.LightColorScheme

/**
 * 웹 페이지(자주 묻는 질문, 개인정보처리방침)를 앱 안의 브라우저 창(Custom Tabs)으로 여는 함수를 돌려준다.
 * 돌려준 함수는 열었으면 true, 열 수 있는 브라우저가 없으면 false다.
 *
 * 툴바는 앱의 상단 바와 같은 색(surface)이고, 라이트·다크는 시스템이 아니라 앱 테마를 따른다.
 * 어느 브라우저로 여는지는 [openWebPage]를 본다.
 *
 * 앱 테마가 바뀌면 다른 함수를 돌려주므로, 일회성 이벤트를 모으는 LaunchedEffect 안에서 부를 때는
 * rememberUpdatedState로 최신 함수를 읽어야 한다.
 */
@Composable
fun rememberWebPageOpener(): (String) -> Boolean {
    val context = LocalContext.current
    // 지금 그리는 테마(앱 설정의 라이트·다크)의 배경 밝기로 판단한다. 시스템 테마와 달라도 앱을 따른다
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return remember(context, isDarkTheme) {
        val customTabsIntent = customTabsIntent(isDarkTheme)
        val opener: (String) -> Boolean = { url -> openWebPage(context, customTabsIntent, url) }
        opener
    }
}

/**
 * 툴바 색을 앱의 라이트·다크 상단 바 색으로 둘 다 넘기고, 어느 쪽을 쓸지는 [isDarkTheme](앱 테마)로 정한다.
 * setColorScheme을 정하지 않으면 브라우저가 시스템 테마를 따르므로 앱 다크 + 시스템 라이트에서 어긋난다.
 */
internal fun customTabsIntent(isDarkTheme: Boolean): CustomTabsIntent = CustomTabsIntent.Builder()
    .setShowTitle(true)
    .setColorScheme(
        if (isDarkTheme) CustomTabsIntent.COLOR_SCHEME_DARK else CustomTabsIntent.COLOR_SCHEME_LIGHT
    )
    .setColorSchemeParams(
        CustomTabsIntent.COLOR_SCHEME_LIGHT,
        LightColorScheme.surface.toParams()
    )
    .setColorSchemeParams(
        CustomTabsIntent.COLOR_SCHEME_DARK,
        DarkColorScheme.surface.toParams()
    )
    // 색 체계를 모르는 브라우저가 쓰는 값. 지금 앱 테마의 색을 넣는다
    .setDefaultColorSchemeParams(
        (if (isDarkTheme) DarkColorScheme else LightColorScheme).surface.toParams()
    )
    .build()

private fun Color.toParams(): CustomTabColorSchemeParams = CustomTabColorSchemeParams.Builder()
    .setToolbarColor(toArgb())
    .setNavigationBarColor(toArgb())
    .build()

/**
 * [url]을 연다. 열었으면 true, 열 수 있는 브라우저가 없으면 false.
 *
 * 1. 기본 브라우저가 Custom Tabs를 지원하면 그 브라우저로 연다(사용자의 선택을 먼저 따른다).
 * 2. 기본 브라우저가 지원하지 않으면(네이버 앱 등) 지원하는 다른 브라우저(Chrome 등)의 Custom Tabs로 연다.
 * 3. 지원하는 브라우저가 없으면 같은 Intent를 기본 브라우저가 일반 웹 페이지 열기로 처리한다.
 * 4. 브라우저가 아예 없으면 예외가 나므로 false.
 *
 * 지원 브라우저 조회는 매니페스트의 `<queries>`가 있어야 Android 11+에서도 결과가 나온다.
 */
internal fun openWebPage(
    context: Context,
    customTabsIntent: CustomTabsIntent,
    url: String
): Boolean {
    // getPackageName은 후보 목록 앞에 기본 브라우저를 넣어 확인하므로(ignoreDefault = false),
    // 기본 브라우저가 지원하면 그것을, 아니면 목록의 첫 지원 브라우저를 고른다.
    // 목록을 넘기지 않으면 기본 브라우저만 확인해 다른 지원 브라우저로 넘어가지 않는다
    val supporting = context.packageManager
        .queryIntentServices(Intent(CustomTabsService.ACTION_CUSTOM_TABS_CONNECTION), 0)
        .map { it.serviceInfo.packageName }
    val customTabsPackage = CustomTabsClient.getPackageName(context, supporting, false)
    customTabsIntent.intent.setPackage(customTabsPackage)
    if (customTabsIntent.launchSafely(context, url)) return true
    // 고른 브라우저를 열지 못했으면 기본 브라우저에 맡긴다
    if (customTabsPackage == null) return false
    customTabsIntent.intent.setPackage(null)
    return customTabsIntent.launchSafely(context, url)
}

private fun CustomTabsIntent.launchSafely(context: Context, url: String): Boolean = try {
    launchUrl(context, url.toUri())
    true
} catch (e: ActivityNotFoundException) {
    false
}
