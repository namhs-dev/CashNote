package com.namhs.cashnote.presentation.whatsnew

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.component.withLineBreaksOnlyAtSpaces
import com.namhs.cashnote.presentation.theme.CashNoteTheme

/**
 * 업데이트 후 바뀐 점 안내. 문구는 strings.xml의 whats_new 배열이다.
 * 확인·바깥·뒤로 가기 모두 [onDismiss] 하나로 닫고, 이번 버전은 봤다고 저장한다
 */
@Composable
fun WhatsNewDialog(
    onDismiss: () -> Unit,
    items: List<String> = stringArrayResource(R.array.whats_new).filter { it.isNotBlank() }
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.whats_new_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items.forEach { item -> WhatsNewItem(item) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_confirm))
            }
        }
    )
}

/**
 * • 한 줄. 글이 길어 줄이 넘어가도 둘째 줄이 점 아래가 아니라 글 첫머리에 맞춰진다. 스크린리더는 글만 읽는다.
 * "부" / "드럽게"처럼 단어 중간에서 끊기지 않게 띄어쓰기에서만 줄을 바꾸고,
 * 스크린리더에는 보이지 않는 문자가 없는 원래 문장을 준다 (#228)
 */
@Composable
private fun WhatsNewItem(text: String) {
    Row(modifier = Modifier.semantics(mergeDescendants = true) {}) {
        Text(text = BULLET, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(8.dp))
        Text(
            text = remember(text) { text.withLineBreaksOnlyAtSpaces() },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics { this.text = AnnotatedString(text) }
        )
    }
}

private const val BULLET = "•"

@Preview(name = "라이트", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "다크", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WhatsNewDialogPreview() {
    CashNoteTheme {
        WhatsNewDialog(onDismiss = {})
    }
}
