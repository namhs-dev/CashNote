package com.namhs.cashnote.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.namhs.cashnote.presentation.applock.AppLockPinResult
import com.namhs.cashnote.presentation.applock.AppLockPinRoute
import com.namhs.cashnote.presentation.cardnotification.CardNotificationSettingsRoute
import com.namhs.cashnote.presentation.cardpayment.CardPaymentListRoute
import com.namhs.cashnote.presentation.category.CategoryManageRoute
import com.namhs.cashnote.presentation.home.HomeRoute
import com.namhs.cashnote.presentation.licenses.OssLicensesRoute
import com.namhs.cashnote.presentation.navigation.AppLaunchRequest
import com.namhs.cashnote.presentation.navigation.AppLaunchTarget
import com.namhs.cashnote.presentation.navigation.CashNoteDestination
import com.namhs.cashnote.presentation.navigation.CashNoteNavigationBar
import com.namhs.cashnote.presentation.navigation.NavTransitions
import com.namhs.cashnote.presentation.navigation.TopLevelDestination
import com.namhs.cashnote.presentation.onboarding.OnboardingRoute
import com.namhs.cashnote.presentation.pending.PendingPaymentListRoute
import com.namhs.cashnote.presentation.quickrecord.QuickRecordRoute
import com.namhs.cashnote.presentation.recurring.RecurringEditRoute
import com.namhs.cashnote.presentation.recurring.RecurringListRoute
import com.namhs.cashnote.presentation.settings.SettingsRoute
import com.namhs.cashnote.presentation.statistics.StatisticsRoute
import com.namhs.cashnote.presentation.transaction.SavedRecord
import com.namhs.cashnote.presentation.transaction.TransactionEditRoute
import com.namhs.cashnote.presentation.update.AppUpdateRoute
import com.namhs.cashnote.presentation.update.AppUpdateViewModel
import com.namhs.cashnote.presentation.whatsnew.WhatsNewDialog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * @param launchTargets 알림 버튼·바로가기로 열 화면. MainActivity가 받은 Intent를 일회성 이벤트로 넘긴다
 * @param showWhatsNew 업데이트 후 바뀐 점 안내를 띄울 차례인지. 홈이 보일 때만 띄운다
 * @param isOpeningLaunchTarget [launchTargets]의 화면으로 아직 이동하지 않았는지
 * @param onLaunchTargetOpened [launchTargets]의 화면으로 이동을 마쳤을 때
 * @param onWhatsNewDismissed 바뀐 점 안내를 닫았을 때(확인·바깥·뒤로 가기)
 */
@Composable
fun CashNoteApp(
    modifier: Modifier = Modifier,
    launchTargets: Flow<AppLaunchRequest> = emptyFlow(),
    showWhatsNew: Boolean = false,
    isOpeningLaunchTarget: Boolean = false,
    onLaunchTargetOpened: () -> Unit = {},
    onWhatsNewDismissed: () -> Unit = {}
) {
    val navController = rememberNavController()
    val currentDestination = navController.currentBackStackEntryAsState().value?.destination
    // 현재 화면이 탭이 아니면(입력 화면 등) null → 하단 바를 숨긴다
    val currentTab = TopLevelDestination.entries.firstOrNull { tab ->
        currentDestination?.hierarchy?.any { it.hasRoute(tab.destination::class) } == true
    }
    // 앱 전체 안내(인앱 업데이트 다시 시작)용. 화면별 안내는 각 화면의 스낵바를 쓴다
    val appSnackbarHostState = remember { SnackbarHostState() }

    // 화면을 그리지 않고 업데이트 확인·안내만 한다. NavHost 바깥이라 ViewModel이 Activity 범위다.
    // 강제 업데이트 중에는 바뀐 점 안내를 띄우지 않도록 같은 ViewModel의 상태를 함께 본다
    val appUpdateViewModel: AppUpdateViewModel = hiltViewModel()
    val appUpdateState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()
    AppUpdateRoute(snackbarHostState = appSnackbarHostState, viewModel = appUpdateViewModel)

    // NavHost가 그래프를 정한 뒤(첫 컴포지션 후) 실행되므로 앱이 막 켜질 때도 바로 이동할 수 있다
    val currentOnLaunchTargetOpened by rememberUpdatedState(onLaunchTargetOpened)
    LaunchedEffect(navController, launchTargets) {
        launchTargets.collect { request ->
            navController.openLaunchTarget(request)
            currentOnLaunchTargetOpened()
        }
    }

    if (
        shouldDisplayWhatsNew(
            showWhatsNew = showWhatsNew,
            isHomeVisible = currentTab == TopLevelDestination.HOME,
            isUpdateRequired = appUpdateState.isUpdateRequired,
            isOpeningLaunchTarget = isOpeningLaunchTarget
        )
    ) {
        WhatsNewDialog(onDismiss = onWhatsNewDismissed)
    }

    // 하단 탭 바의 실제 높이(시스템 내비게이션 바 포함). 탭 화면이 이만큼 아래를 비운다.
    // 탭 바가 숨어 있는 동안에도 마지막 값을 유지해 탭 화면 크기가 바뀌지 않게 한다
    val density = LocalDensity.current
    var tabBarHeight by remember { mutableStateOf(0.dp) }
    // 탭 바가 내려가며 사라지는 동안에도 떠나온 탭을 선택한 채로 그린다
    var lastTab by remember { mutableStateOf(TopLevelDestination.HOME) }
    LaunchedEffect(currentTab) { currentTab?.let { lastTab = it } }

    Scaffold(
        modifier = modifier,
        snackbarHost = {
            // 바깥 Scaffold는 insets가 0이라 스낵바 여백을 직접 준다.
            // 좌우는 항상(가로 화면의 옆쪽 내비게이션 바), 아래는 하단 바가 없을 때만
            // (내비게이션 바·키보드). 하단 바가 있으면 스낵바가 그 위에 놓인다
            val snackbarSides = if (currentTab == null) {
                WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
            } else {
                WindowInsetsSides.Horizontal
            }
            SnackbarHost(
                hostState = appSnackbarHostState,
                modifier = Modifier
                    .padding(bottom = if (currentTab == null) 0.dp else tabBarHeight)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(snackbarSides))
            )
        },
        // 시스템 바 여백은 각 화면이 직접 처리한다
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        // 하단 탭 바를 Scaffold의 bottomBar에 두면 탭 화면과 하위 화면을 오갈 때 NavHost 영역이
        // 탭 바 높이만큼 한 번에 줄거나 늘어, 빠져나가는 화면이 위아래로 툭 밀린다 (#291).
        // NavHost는 늘 전체 높이를 쓰고 탭 화면만 탭 바 높이를 비우며, 탭 바는 그 위에 겹쳐
        // 화면 전환과 같은 시간 동안 밀려 올라오고 내려가게 한다
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            CashNoteNavHost(
                navController = navController,
                tabBarHeight = tabBarHeight
            )
            // NavHost가 첫 화면(내역)을 정하기 전에도 보이게 해, 앱을 켤 때 탭 바가 밀려 올라오지 않게 한다
            AnimatedVisibility(
                visible = currentTab != null || currentDestination == null,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(tween(NavTransitions.DURATION_MILLIS)) { it },
                exit = slideOutVertically(tween(NavTransitions.DURATION_MILLIS)) { it }
            ) {
                CashNoteNavigationBar(
                    currentTab = currentTab ?: lastTab,
                    onTabClick = { tab -> navController.navigateToTab(tab) },
                    modifier = Modifier.onSizeChanged { size ->
                        tabBarHeight = with(density) { size.height.toDp() }
                    }
                )
            }
        }
    }
}

/** 앱의 화면들. 탭 화면(내역·통계·설정)은 [tabBarHeight]만큼 아래를 비워 하단 탭 바에 가리지 않게 한다 */
@Composable
private fun CashNoteNavHost(navController: NavHostController, tabBarHeight: Dp) {
    val tabModifier = Modifier.padding(bottom = tabBarHeight)
    NavHost(
        navController = navController,
        startDestination = CashNoteDestination.Home,
        modifier = Modifier.fillMaxSize(),
        enterTransition = NavTransitions.enter,
        exitTransition = NavTransitions.exit,
        popEnterTransition = NavTransitions.popEnter,
        popExitTransition = NavTransitions.popExit,
        predictivePopEnterTransition = NavTransitions.predictivePopEnter,
        predictivePopExitTransition = NavTransitions.predictivePopExit
    ) {
        // 화면 이동은 모두 ifCurrent로 감싸 연타해도 한 번만 열리고 닫히게 한다 (#274)
        composable<CashNoteDestination.Home> { entry ->
            // 입력 화면이 돌려준 방금 저장한 내역. 홈이 받으면 바로 지운다 (#332)
            val savedRecord by entry.savedStateHandle
                .getStateFlow<SavedRecord?>(KEY_SAVED_RECORD, null)
                .collectAsStateWithLifecycle()
            Box(tabModifier) {
                HomeRoute(
                    onNavigateToEdit = { transactionId ->
                        navController.ifCurrent(entry) {
                            navigate(CashNoteDestination.TransactionEdit(transactionId))
                        }
                    },
                    onNavigateToPendingList = {
                        navController.ifCurrent(entry) {
                            navigate(CashNoteDestination.PendingPaymentList)
                        }
                    },
                    onNavigateToCardPaymentList = {
                        navController.ifCurrent(entry) {
                            navigate(CashNoteDestination.CardPaymentList)
                        }
                    },
                    savedRecord = savedRecord,
                    onSavedRecordHandled = {
                        entry.savedStateHandle[KEY_SAVED_RECORD] = null
                    }
                )
            }
        }
        composable<CashNoteDestination.Statistics> {
            Box(tabModifier) { StatisticsRoute() }
        }
        composable<CashNoteDestination.Settings> { entry ->
            // PIN 입력 화면이 돌려준 결과. 설정 화면의 자리에 남겨 두고, 스낵바로 알린 뒤 지운다
            val appLockPinResult by entry.savedStateHandle
                .getStateFlow<String?>(KEY_APP_LOCK_PIN_RESULT, null)
                .collectAsStateWithLifecycle()
            Box(tabModifier) {
                SettingsRoute(
                    onNavigateToAppLockPin = { mode ->
                        navController.ifCurrent(entry) {
                            navigate(CashNoteDestination.AppLockPin(mode))
                        }
                    },
                    appLockPinResult = appLockPinResult?.let(AppLockPinResult::valueOf),
                    onAppLockPinResultShown = {
                        entry.savedStateHandle[KEY_APP_LOCK_PIN_RESULT] = null
                    },
                    onNavigateToCategoryManage = {
                        navController.ifCurrent(entry) {
                            navigate(CashNoteDestination.CategoryManage)
                        }
                    },
                    onNavigateToRecurringList = {
                        navController.ifCurrent(entry) {
                            navigate(CashNoteDestination.RecurringList)
                        }
                    },
                    onNavigateToOssLicenses = {
                        navController.ifCurrent(entry) {
                            navigate(CashNoteDestination.OssLicenses)
                        }
                    },
                    onNavigateToCardNotification = {
                        navController.ifCurrent(entry) {
                            navigate(CashNoteDestination.CardNotificationSettings)
                        }
                    },
                    onNavigateToQuickRecord = {
                        navController.ifCurrent(entry) {
                            navigate(CashNoteDestination.QuickRecord)
                        }
                    },
                    onNavigateToOnboarding = {
                        navController.ifCurrent(entry) {
                            navigate(CashNoteDestination.Onboarding)
                        }
                    }
                )
            }
        }
        // 끝나면 설정으로 돌아온다. 첫 장에서 뒤로 가기도 NavHost가 설정으로 돌려보낸다
        composable<CashNoteDestination.Onboarding> { entry ->
            OnboardingRoute(onFinished = { navController.ifCurrent(entry) { navigateUp() } })
        }
        composable<CashNoteDestination.CategoryManage> { entry ->
            CategoryManageRoute(onBack = { navController.ifCurrent(entry) { navigateUp() } })
        }
        composable<CashNoteDestination.RecurringList> { entry ->
            RecurringListRoute(
                onBack = { navController.ifCurrent(entry) { navigateUp() } },
                onNavigateToPendingList = {
                    navController.ifCurrent(entry) {
                        navigate(CashNoteDestination.PendingPaymentList)
                    }
                },
                onNavigateToEdit = { recurringId ->
                    navController.ifCurrent(entry) {
                        navigate(CashNoteDestination.RecurringEdit(recurringId))
                    }
                }
            )
        }
        composable<CashNoteDestination.RecurringEdit> { entry ->
            RecurringEditRoute(onBack = { navController.ifCurrent(entry) { navigateUp() } })
        }
        // 줄을 누르면 알림과 같은 채워진 입력 화면을 열고, 저장하고 돌아오면 그 줄이 빠져 있다
        composable<CashNoteDestination.PendingPaymentList> { entry ->
            PendingPaymentListRoute(
                onBack = { navController.ifCurrent(entry) { navigateUp() } },
                onNavigateToRecord = { recurringId, dueDate ->
                    navController.ifCurrent(entry) {
                        navigate(
                            CashNoteDestination.TransactionEdit(
                                recurringId = recurringId,
                                recurringDueDate = dueDate.toEpochDay()
                            )
                        )
                    }
                }
            )
        }
        // 줄을 누르면 알림의 금액·날짜·카드로 채운 입력 화면을 열고, 저장하고 돌아오면 그 줄이 빠져 있다 (#130)
        composable<CashNoteDestination.CardPaymentList> { entry ->
            CardPaymentListRoute(
                onBack = { navController.ifCurrent(entry) { navigateUp() } },
                onNavigateToRecord = { cardPaymentId ->
                    navController.ifCurrent(entry) {
                        navigate(
                            CashNoteDestination.TransactionEdit(cardPaymentId = cardPaymentId)
                        )
                    }
                }
            )
        }
        composable<CashNoteDestination.AppLockPin> { entry ->
            AppLockPinRoute(
                onFinished = { result ->
                    navController.ifCurrent(entry) {
                        previousBackStackEntry?.savedStateHandle
                            ?.set(KEY_APP_LOCK_PIN_RESULT, result.name)
                        navigateUp()
                    }
                },
                onNavigateBack = { navController.ifCurrent(entry) { navigateUp() } }
            )
        }
        composable<CashNoteDestination.CardNotificationSettings> { entry ->
            CardNotificationSettingsRoute(
                onBack = { navController.ifCurrent(entry) { navigateUp() } }
            )
        }
        composable<CashNoteDestination.QuickRecord> { entry ->
            QuickRecordRoute(
                onBack = { navController.ifCurrent(entry) { navigateUp() } },
                onNavigateToCardNotification = {
                    navController.ifCurrent(entry) {
                        navigate(CashNoteDestination.CardNotificationSettings)
                    }
                }
            )
        }
        composable<CashNoteDestination.OssLicenses> { entry ->
            OssLicensesRoute(onBack = { navController.ifCurrent(entry) { navigateUp() } })
        }
        composable<CashNoteDestination.TransactionEdit> { entry ->
            TransactionEditRoute(
                onBack = { navController.ifCurrent(entry) { navigateUp() } },
                onSaved = { saved ->
                    navController.ifCurrent(entry) {
                        // 홈으로 돌아갈 때만 넘긴다. 대기 목록에서 열었으면 저장한 줄이 빠져 결과가 보인다
                        previousBackStackEntry
                            ?.takeIf { it.destination.hasRoute<CashNoteDestination.Home>() }
                            ?.savedStateHandle
                            ?.set(KEY_SAVED_RECORD, saved)
                        navigateUp()
                    }
                }
            )
        }
    }
}

/**
 * 바뀐 점 안내를 지금 띄울지. 다른 화면과 겹치지 않게 홈이 보일 때만 띄운다.
 * - 강제 업데이트 안내가 떠 있으면 띄우지 않는다(닫지 않았으니 저장도 하지 않아 다음에 뜬다).
 * - 알림·바로가기·타일로 받은 화면으로 이동하기 전에는 첫 화면이 잠깐 홈이라 띄우지 않는다.
 *   그 화면에서 홈으로 돌아오면 띄운다.
 * - 첫 실행 안내(온보딩) 중에는 이 화면 자체를 그리지 않는다.
 * 인앱 업데이트 "다시 시작" 스낵바는 화면 아래에 남아 있어 같이 떠도 된다.
 */
internal fun shouldDisplayWhatsNew(
    showWhatsNew: Boolean,
    isHomeVisible: Boolean,
    isUpdateRequired: Boolean,
    isOpeningLaunchTarget: Boolean
): Boolean = showWhatsNew && isHomeVisible && !isUpdateRequired && !isOpeningLaunchTarget

private fun NavHostController.openLaunchTarget(request: AppLaunchRequest) {
    when (request.target) {
        // 입력·수정 화면은 지금 화면 위에 연다. 수정하던 화면이 있어도 닫지 않으므로 뒤로 가면 그 화면으로 돌아간다.
        // 앱이 꺼져 있었으면 시작 화면(홈) 위에 열려 뒤로 가면 홈이다.
        // launchSingleTop은 쓰지 않는다. 수정 화면 위에서 쓰면 그 화면의 인자를 바꿔 버린다
        AppLaunchTarget.NEW_TRANSACTION -> navigate(CashNoteDestination.TransactionEdit())

        AppLaunchTarget.EDIT_TRANSACTION ->
            navigate(CashNoteDestination.TransactionEdit(transactionId = request.transactionId))

        AppLaunchTarget.RECORD_RECURRING -> navigate(
            CashNoteDestination.TransactionEdit(
                recurringId = request.recurringId,
                recurringDueDate = request.dueDate?.toEpochDay() ?: 0
            )
        )

        // 탭 이동과 달리 이전 상태를 복원하지 않고 새로 만들어 항상 이번 달을 보여 준다
        AppLaunchTarget.STATISTICS -> navigate(CashNoteDestination.Statistics) {
            popUpTo(graph.findStartDestination().id) { saveState = true }
        }
    }
}

/**
 * [entry]가 아직 맨 위 화면일 때만 이동한다 (#274).
 * 이동하면 맨 위가 바로 바뀌므로, 같은 화면에서 연타한 두 번째 이동은 버려진다.
 * RESUMED 확인과 달리, 들어오는 애니메이션 중이나 앱을 내린 사이 저장이 끝나 닫힐 때는 막지 않는다
 */
private fun NavHostController.ifCurrent(
    entry: NavBackStackEntry,
    block: NavHostController.() -> Unit
) {
    if (currentBackStackEntry?.id == entry.id) block()
}

// 탭 전환 시 백스택이 쌓이지 않게 하고, 탭별 상태(스크롤 등)는 저장·복원한다
private fun NavHostController.navigateToTab(tab: TopLevelDestination) {
    navigate(tab.destination) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/** PIN 입력 화면이 설정 화면에 켜기·변경·끄기 결과(AppLockPinResult 이름)를 남기는 키 (#150) */
private const val KEY_APP_LOCK_PIN_RESULT = "app_lock_pin_result"

/** 입력 화면이 홈에 방금 저장한 내역(SavedRecord)을 남기는 키 (#332) */
private const val KEY_SAVED_RECORD = "saved_record"
