package com.namhs.cashnote.store

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.namhs.cashnote.presentation.cardpayment.CardPaymentListScreen
import com.namhs.cashnote.presentation.category.CategoryManageScreen
import com.namhs.cashnote.presentation.home.HomeScreen
import com.namhs.cashnote.presentation.home.HomeUiState
import com.namhs.cashnote.presentation.navigation.CashNoteNavigationBar
import com.namhs.cashnote.presentation.navigation.TopLevelDestination
import com.namhs.cashnote.presentation.quickrecord.QuickRecordScreen
import com.namhs.cashnote.presentation.recurring.RecurringListScreen
import com.namhs.cashnote.presentation.statistics.StatisticsScreen
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import com.namhs.cashnote.presentation.transaction.TransactionEditScreen
import java.util.TimeZone
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Play 스토어 휴대전화 스크린샷(1080×1920, 9:16)을 만든다.
 *
 * 일반 단위 테스트에서는 제외되고 `gradlew recordRoborazziDebug`로만 실행된다(app/build.gradle.kts).
 * 결과는 docs/store/screenshots에 저장된다. 다시 만드는 방법은 docs/store/README.md 참고.
 *
 * - sdk 36: API 37에서는 Espresso가 없어진 InputManager.getInstance()를 불러 실패한다
 * - ko-rKR: 날짜의 요일을 한국어로 표시한다
 * - w360dp-h640dp-xxhdpi: 360×640dp × 3배 = 1080×1920px
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ko-rKR-w360dp-h640dp-xxhdpi")
class StoreScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    // 환율 갱신 시각을 어느 PC에서 만들어도 한국 시각으로 표시한다
    @Before
    fun useKoreanTimeZone() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))
    }

    @Test
    fun home() = capture("01-home") {
        HomeTab(StoreSampleData.homeLight, scrollOffset = HOME_SCROLL_OFFSET)
    }

    @Test
    fun foreignEdit() = capture("02-foreign-edit") {
        TransactionEditScreen(state = StoreSampleData.foreignEdit, onIntent = {})
    }

    @Test
    fun statistics() = capture("03-statistics") {
        TabFrame(TopLevelDestination.STATISTICS) {
            StatisticsScreen(state = StoreSampleData.statistics, onIntent = {})
        }
    }

    @Test
    fun categoryManage() = capture("04-category-manage") {
        CategoryManageScreen(state = StoreSampleData.categoryManage, onIntent = {})
    }

    @Test
    fun homeDark() = capture("05-home-dark", darkTheme = true) {
        HomeTab(StoreSampleData.homeDark, scrollOffset = HOME_DARK_SCROLL_OFFSET)
    }

    // 설정 > 반복 거래. 탭 화면이 아니라 하단 바 없이 그린다 (#104)
    @Test
    fun recurringList() = capture("06-recurring") {
        RecurringListScreen(state = StoreSampleData.recurringList, onIntent = {})
    }

    // 홈의 "카드 결제 N건 기록 대기"에서 여는 목록. 탭 화면이 아니라 하단 바 없이 그린다 (#130)
    @Test
    fun cardPaymentList() = capture("07-card-payment") {
        CardPaymentListScreen(state = StoreSampleData.cardPaymentList, onIntent = {})
    }

    // 설정 > 빠른 기록 방법. 앱을 열지 않고 기록하는 방법을 한 장에 모은다 (#248).
    // 대부분의 기기처럼 위젯·타일을 바로 추가할 수 있는(+) 모습으로 그린다
    @Test
    fun quickRecord() = capture("08-quick-record") {
        QuickRecordScreen(state = StoreSampleData.quickRecord, onIntent = {})
    }

    private fun capture(name: String, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        composeRule.setContent {
            CashNoteTheme(darkTheme = darkTheme, content = content)
        }
        // 테스트는 app 모듈 폴더에서 실행된다
        composeRule.onRoot().captureRoboImage("../docs/store/screenshots/$name.png")
    }
}

/**
 * 내역(01)의 목록을 올리는 정도. 날짜 머리글은 고정되고 첫 거래의 위쪽 여백만 머리글 밑으로 들어간다.
 * 이보다 더 올리면 첫 거래의 제목이 머리글에 가려진다
 */
private val HOME_SCROLL_OFFSET = 12.dp

/**
 * 내역 다크(05)의 목록을 올리는 정도. 외화 거래가 한 건이라 날짜와 첫 거래 사이 간격을 거의 그대로 두고,
 * 16일 금액의 끝 글자가 추가(+) 버튼의 둥근 모서리 밖으로 삐져나오지 않을 만큼만 올린다 (#304)
 */
private val HOME_DARK_SCROLL_OFFSET = 4.dp

/**
 * 하단 바를 붙인 내역 화면. 01은 대기 카드가 들어가 목록이 내려온 만큼 [scrollOffset]으로 살짝 올려,
 * 두 번째 외화 거래가 추가(+) 버튼에 닿지 않고 맨 아래 거래 제목도 반쯤 잘리지 않게 한다 (#248)
 */
@Composable
private fun HomeTab(state: HomeUiState, scrollOffset: Dp) {
    val scrollOffsetPx = with(LocalDensity.current) { scrollOffset.roundToPx() }
    TabFrame(TopLevelDestination.HOME) {
        HomeScreen(
            state = state,
            onIntent = {},
            listState = rememberLazyListState(initialFirstVisibleItemScrollOffset = scrollOffsetPx)
        )
    }
}

/** 앱의 CashNoteApp처럼 탭 화면 아래에 하단 바를 붙인다 */
@Composable
private fun TabFrame(tab: TopLevelDestination, content: @Composable () -> Unit) {
    Scaffold(
        bottomBar = { CashNoteNavigationBar(currentTab = tab, onTabClick = {}) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(Modifier.padding(innerPadding)) { content() }
    }
}
