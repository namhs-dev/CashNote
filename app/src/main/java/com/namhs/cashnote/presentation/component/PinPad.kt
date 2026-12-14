package com.namhs.cashnote.presentation.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.theme.CashNoteTheme

/**
 * 입력한 PIN 자릿수를 점으로 보여 준다. 앱 잠금의 PIN 설정·확인 화면과 잠금 화면이 함께 쓴다 (#150).
 *
 * 숫자는 보여 주지 않고, 화면 읽기에는 "4자리 중 2자리 입력함"처럼 개수만 읽어 준다.
 * 한 자리 누를 때마다 바뀐 개수를 바로 읽도록 라이브 영역으로 둔다
 */
@Composable
internal fun PinDots(length: Int, filled: Int, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.app_lock_pin_progress, length, filled)
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier.clearAndSetSemantics {
            contentDescription = description
            liveRegion = LiveRegionMode.Polite
        }
    ) {
        val color = MaterialTheme.colorScheme.primary
        repeat(length) { index ->
            val dotModifier = Modifier.size(16.dp)
            Box(
                modifier = if (index < filled) {
                    dotModifier.background(color, CircleShape)
                } else {
                    dotModifier.border(2.dp, color, CircleShape)
                }
            )
        }
    }
}

/**
 * 숫자 키패드: 1~9, 0, 지우기. 휴대폰 잠금 화면과 같은 배치다.
 *
 * [enabled]가 false면(틀린 횟수가 많아 기다리는 중, PIN 확인 중) 눌러도 아무 일도 없다.
 * 숫자 버튼은 글자를, 지우기 버튼은 "지우기"를 화면 읽기에 읽어 준다
 */
@Composable
internal fun PinPad(
    onDigit: (Char) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        DIGIT_ROWS.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                row.forEach { digit ->
                    DigitKey(digit = digit, enabled = enabled, onClick = { onDigit(digit) })
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 0을 가운데에 두려고 왼쪽 칸은 비운다
            Spacer(Modifier.size(KEY_SIZE))
            DigitKey(digit = '0', enabled = enabled, onClick = { onDigit('0') })
            IconButton(
                onClick = onDelete,
                enabled = enabled,
                modifier = Modifier.size(KEY_SIZE)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_backspace),
                    contentDescription = stringResource(R.string.app_lock_pin_delete)
                )
            }
        }
    }
}

@Composable
private fun DigitKey(digit: Char, enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        modifier = Modifier.size(KEY_SIZE)
    ) {
        Text(text = digit.toString(), style = MaterialTheme.typography.headlineMedium)
    }
}

private val DIGIT_ROWS = listOf("123", "456", "789").map { it.toList() }

// 손가락으로 누르기 쉬운 크기. 6인치 화면 세로에 4줄이 넉넉히 들어간다
private val KEY_SIZE = 72.dp

@Preview(showBackground = true)
@Composable
private fun PinPadPreview() {
    CashNoteTheme {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PinDots(length = 4, filled = 2)
            Spacer(Modifier.size(32.dp))
            PinPad(onDigit = {}, onDelete = {})
        }
    }
}
