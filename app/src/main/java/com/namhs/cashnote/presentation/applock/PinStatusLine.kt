package com.namhs.cashnote.presentation.applock

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.R

/**
 * PIN 점과 키패드 사이의 오류·대기 안내 또는 확인 중 표시 (#150).
 * PIN 설정·변경·끄기 화면과 잠금 화면이 함께 쓴다. 안내가 생겨도 키패드가 밀리지 않게 높이를 잡아 둔다.
 *
 * 대기 안내는 1초마다 바뀌므로 화면 읽기가 계속 읽지 않게 라이브 영역으로 두지 않는다
 */
@Composable
internal fun PinStatusLine(
    isWorking: Boolean,
    lockRemainingSeconds: Long,
    message: AppLockPinMessage?,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
    ) {
        when {
            isWorking -> CircularProgressIndicator(modifier = Modifier.size(24.dp))

            lockRemainingSeconds > 0 -> Text(
                text = stringResource(R.string.app_lock_locked_out, waitText(lockRemainingSeconds)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )

            message != null -> Text(
                text = messageText(message),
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
