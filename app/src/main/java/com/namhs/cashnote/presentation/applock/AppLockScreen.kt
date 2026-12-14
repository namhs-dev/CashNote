package com.namhs.cashnote.presentation.applock

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.component.PinDots
import com.namhs.cashnote.presentation.component.PinPad
import com.namhs.cashnote.presentation.theme.CashNoteTheme

/**
 * 앱 잠금 화면 (#150). MainActivity가 잠긴 동안 앱 화면 대신 그린다.
 *
 * [viewModel]은 MainActivity 범위의 것을 넘겨받는다(잠금 여부를 MainActivity도 본다).
 */
@Composable
fun AppLockRoute(viewModel: AppLockViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current

    // 뒤로 가기로 Activity가 끝나지 않게 막고, 앱을 뒤로 보낸다
    BackHandler { viewModel.onIntent(AppLockIntent.BackPressed) }

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                AppLockSideEffect.MoveTaskToBack -> activity?.moveTaskToBack(true)
            }
        }
    }

    AppLockScreen(state = state, onIntent = viewModel::onIntent)
}

/** 앱 아이콘 → 앱 이름 → 안내 → 점 → 오류·대기 안내 → 키패드. 가로 화면에서는 스크롤된다 */
@Composable
fun AppLockScreen(
    state: AppLockUiState,
    onIntent: (AppLockIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(modifier = modifier.fillMaxSize()) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            AppIcon()
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.app_lock_prompt_unlock),
                style = MaterialTheme.typography.titleMedium
            )
            PinDots(
                length = state.pinLength,
                filled = state.enteredCount,
                modifier = Modifier.padding(top = 8.dp)
            )
            PinStatusLine(
                isWorking = state.isWorking,
                lockRemainingSeconds = state.lockRemainingSeconds,
                message = state.message
            )
            PinPad(
                onDigit = { onIntent(AppLockIntent.DigitPressed(it)) },
                onDelete = { onIntent(AppLockIntent.DeletePressed) },
                enabled = state.isInputEnabled
            )
        }
    }
}

/** 런처 아이콘과 같은 배경·전경을 겹쳐 동그랗게 보여 준다. 앱 이름이 바로 아래 있어 화면 읽기는 건너뛴다 */
@Composable
private fun AppIcon() {
    Box(
        modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize()
        )
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AppLockScreenPreview() {
    CashNoteTheme {
        AppLockScreen(
            state = AppLockUiState(isLoaded = true, isLocked = true, enteredCount = 2),
            onIntent = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AppLockScreenLockedOutPreview() {
    CashNoteTheme {
        AppLockScreen(
            state = AppLockUiState(isLoaded = true, isLocked = true, lockRemainingSeconds = 42),
            onIntent = {}
        )
    }
}
