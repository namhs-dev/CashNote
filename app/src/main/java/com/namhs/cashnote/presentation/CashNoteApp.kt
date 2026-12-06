package com.namhs.cashnote.presentation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.namhs.cashnote.presentation.category.CategoryManageRoute
import com.namhs.cashnote.presentation.home.HomeRoute
import com.namhs.cashnote.presentation.licenses.OssLicensesRoute
import com.namhs.cashnote.presentation.navigation.CashNoteDestination
import com.namhs.cashnote.presentation.navigation.CashNoteNavigationBar
import com.namhs.cashnote.presentation.navigation.TopLevelDestination
import com.namhs.cashnote.presentation.settings.SettingsRoute
import com.namhs.cashnote.presentation.statistics.StatisticsRoute
import com.namhs.cashnote.presentation.transaction.TransactionEditRoute
import com.namhs.cashnote.presentation.update.AppUpdateRoute

@Composable
fun CashNoteApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val currentDestination = navController.currentBackStackEntryAsState().value?.destination
    // 현재 화면이 탭이 아니면(입력 화면 등) null → 하단 바를 숨긴다
    val currentTab = TopLevelDestination.entries.firstOrNull { tab ->
        currentDestination?.hierarchy?.any { it.hasRoute(tab.destination::class) } == true
    }
    // 앱 전체 안내(인앱 업데이트 다시 시작)용. 화면별 안내는 각 화면의 스낵바를 쓴다
    val appSnackbarHostState = remember { SnackbarHostState() }

    // 화면을 그리지 않고 업데이트 확인·안내만 한다. NavHost 바깥이라 ViewModel이 Activity 범위다
    AppUpdateRoute(snackbarHostState = appSnackbarHostState)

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
                modifier = Modifier.windowInsetsPadding(
                    WindowInsets.safeDrawing.only(snackbarSides)
                )
            )
        },
        bottomBar = {
            if (currentTab != null) {
                CashNoteNavigationBar(
                    currentTab = currentTab,
                    onTabClick = { tab -> navController.navigateToTab(tab) }
                )
            }
        },
        // 시스템 바 여백은 각 화면이 직접 처리한다
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = CashNoteDestination.Home,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable<CashNoteDestination.Home> {
                HomeRoute(
                    onNavigateToEdit = { transactionId ->
                        navController.navigate(CashNoteDestination.TransactionEdit(transactionId))
                    }
                )
            }
            composable<CashNoteDestination.Statistics> { StatisticsRoute() }
            composable<CashNoteDestination.Settings> {
                SettingsRoute(
                    onNavigateToCategoryManage = {
                        navController.navigate(CashNoteDestination.CategoryManage)
                    },
                    onNavigateToOssLicenses = {
                        navController.navigate(CashNoteDestination.OssLicenses)
                    }
                )
            }
            composable<CashNoteDestination.CategoryManage> {
                CategoryManageRoute(onBack = { navController.navigateUp() })
            }
            composable<CashNoteDestination.OssLicenses> {
                OssLicensesRoute(onBack = { navController.navigateUp() })
            }
            composable<CashNoteDestination.TransactionEdit> {
                TransactionEditRoute(onBack = { navController.navigateUp() })
            }
        }
    }
}

// 탭 전환 시 백스택이 쌓이지 않게 하고, 탭별 상태(스크롤 등)는 저장·복원한다
private fun NavHostController.navigateToTab(tab: TopLevelDestination) {
    navigate(tab.destination) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
