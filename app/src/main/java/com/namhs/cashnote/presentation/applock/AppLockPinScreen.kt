package com.namhs.cashnote.presentation.applock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.component.PinDots
import com.namhs.cashnote.presentation.component.PinPad
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import kotlinx.coroutines.launch

@Composable
fun AppLockPinRoute(
    onFinished: (AppLockPinResult) -> Unit,
    onNavigateBack: () -> Unit,
    viewModel: AppLockPinViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                is AppLockPinSideEffect.Finished -> onFinished(effect.result)

                AppLockPinSideEffect.NavigateBack -> onNavigateBack()

                is AppLockPinSideEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(resources.getString(effect.messageRes))
                }
            }
        }
    }

    AppLockPinScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState
    )
}

/** 제목 → 안내 → 점 → 오류·대기 안내 → 키패드를 가운데에 쌓는다. 가로 화면에서는 스크롤된다 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLockPinScreen(
    state: AppLockPinUiState,
    onIntent: (AppLockPinIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(state.mode.titleRes)) },
                navigationIcon = {
                    IconButton(onClick = { onIntent(AppLockPinIntent.BackClicked) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_navigate_back)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            // 단계가 바뀌면 화면 읽기가 새 안내를 읽어 준다
            Text(
                text = stringResource(state.step.promptRes),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            PinDots(length = state.pinLength, filled = state.enteredCount)
            StatusLine(state)
            PinPad(
                onDigit = { onIntent(AppLockPinIntent.DigitPressed(it)) },
                onDelete = { onIntent(AppLockPinIntent.DeletePressed) },
                enabled = state.isInputEnabled
            )
        }
    }
}

/**
 * 오류·대기 안내 또는 확인 중 표시. 안내가 생겨도 키패드가 밀리지 않게 높이를 잡아 둔다.
 *
 * 대기 안내는 1초마다 바뀌므로 화면 읽기가 계속 읽지 않게 라이브 영역으로 두지 않는다
 */
@Composable
private fun StatusLine(state: AppLockPinUiState) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        when {
            state.isWorking -> CircularProgressIndicator(modifier = Modifier.size(24.dp))

            state.isLockedOut -> Text(
                text = stringResource(
                    R.string.app_lock_locked_out,
                    waitText(state.lockRemainingSeconds)
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )

            state.message != null -> Text(
                text = messageText(state.message),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

@Composable
private fun messageText(message: AppLockPinMessage): String = when (message) {
    AppLockPinMessage.Mismatch -> stringResource(R.string.app_lock_mismatch)
    is AppLockPinMessage.Wrong -> stringResource(R.string.app_lock_wrong, message.remainingAttempts)
}

/** 남은 대기: 1분 이상이면 "4분 30초", 미만이면 "30초" */
@Composable
private fun waitText(seconds: Long): String {
    val minutes = (seconds / 60).toInt()
    val rest = (seconds % 60).toInt()
    return if (minutes > 0) {
        stringResource(R.string.app_lock_wait_minutes, minutes, rest)
    } else {
        stringResource(R.string.app_lock_wait_seconds, rest)
    }
}

private val AppLockPinMode.titleRes: Int
    get() = when (this) {
        AppLockPinMode.ENABLE -> R.string.app_lock_enable_title
        AppLockPinMode.CHANGE -> R.string.app_lock_change_title
        AppLockPinMode.DISABLE -> R.string.app_lock_disable_title
    }

private val AppLockPinStep.promptRes: Int
    get() = when (this) {
        AppLockPinStep.CURRENT -> R.string.app_lock_prompt_current
        AppLockPinStep.NEW -> R.string.app_lock_prompt_new
        AppLockPinStep.CONFIRM -> R.string.app_lock_prompt_confirm
    }

@Preview(showBackground = true)
@Composable
private fun AppLockPinScreenPreview() {
    CashNoteTheme {
        AppLockPinScreen(
            state = AppLockPinUiState(
                mode = AppLockPinMode.CHANGE,
                step = AppLockPinStep.CURRENT,
                enteredCount = 0,
                message = AppLockPinMessage.Wrong(remainingAttempts = 3)
            ),
            onIntent = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AppLockPinScreenLockedOutPreview() {
    CashNoteTheme {
        AppLockPinScreen(
            state = AppLockPinUiState(
                mode = AppLockPinMode.DISABLE,
                step = AppLockPinStep.CURRENT,
                lockRemainingSeconds = 270
            ),
            onIntent = {}
        )
    }
}
