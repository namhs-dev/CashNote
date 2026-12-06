package com.namhs.cashnote.presentation.update

import android.content.res.Configuration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.DialogProperties
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.theme.CashNoteTheme

/**
 * 업데이트 안내 화면. 강제 업데이트일 때만 다이얼로그를 그리고, 그 밖에는 아무것도 그리지 않는다.
 *
 * 강제 다이얼로그는 뒤로 가기·바깥 터치로 닫히지 않는다. 다이얼로그 창이 모달이라
 * 떠 있는 동안 아래 화면을 조작할 수 없다.
 */
@Composable
fun AppUpdateScreen(state: AppUpdateUiState, onIntent: (AppUpdateIntent) -> Unit) {
    if (state.isUpdateRequired) {
        RequiredUpdateDialog(onUpdateClick = { onIntent(AppUpdateIntent.RequiredUpdateClicked) })
    }
}

@Composable
private fun RequiredUpdateDialog(onUpdateClick: () -> Unit) {
    AlertDialog(
        // 닫을 수 없는 안내라 닫기 요청은 무시한다
        onDismissRequest = {},
        title = { Text(stringResource(R.string.update_required_title)) },
        text = { Text(stringResource(R.string.update_required_message)) },
        confirmButton = {
            TextButton(onClick = onUpdateClick) {
                Text(stringResource(R.string.action_update))
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false
        )
    )
}

@Preview(name = "강제 업데이트", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "강제 업데이트 · 다크", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "강제 업데이트 · 글꼴 2배", fontScale = 2f)
@Composable
private fun RequiredUpdateDialogPreview() {
    CashNoteTheme {
        AppUpdateScreen(state = AppUpdateUiState(isUpdateRequired = true), onIntent = {})
    }
}
