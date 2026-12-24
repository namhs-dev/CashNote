package com.namhs.cashnote.presentation.applock

import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.AuthenticationRequest
import androidx.biometric.AuthenticationRequest.Biometric.Fallback
import androidx.biometric.AuthenticationRequest.Biometric.Strength
import androidx.biometric.AuthenticationResult
import androidx.biometric.compose.rememberAuthenticationLauncher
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.component.PinDots
import com.namhs.cashnote.presentation.component.PinPad
import com.namhs.cashnote.presentation.theme.CashNoteTheme

/**
 * 앱 잠금 화면 (#150). MainActivity가 잠긴 동안 앱 화면 대신 그린다.
 *
 * [viewModel]은 MainActivity 범위의 것을 넘겨받는다(잠금 여부를 MainActivity도 본다).
 * 지문 인증 창과 휴대폰 잠금 본인 확인 창은 시스템 창이라 여기서 띄우고 결과만 ViewModel에 넘긴다.
 */
@Composable
fun AppLockRoute(viewModel: AppLockViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptic = LocalHapticFeedback.current

    val biometricLauncher = rememberAuthenticationLauncher { result ->
        viewModel.onIntent(AppLockIntent.BiometricResult(result is AuthenticationResult.Success))
    }
    val credentialLauncher = rememberAuthenticationLauncher { result ->
        viewModel.onIntent(
            AppLockIntent.DeviceCredentialResult(result is AuthenticationResult.Success)
        )
    }
    // Android 10 이하의 휴대폰 잠금 확인 화면
    val legacyCredentialLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            viewModel.onIntent(
                AppLockIntent.DeviceCredentialResult(it.resultCode == Activity.RESULT_OK)
            )
        }

    // 뒤로 가기로 Activity가 끝나지 않게 막는다
    BackHandler { viewModel.onIntent(AppLockIntent.BackPressed) }

    // 보안 설정에서 화면 잠금이나 지문을 바꾸고 돌아올 수 있으므로 보일 때마다 다시 확인한다
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onIntent(
            AppLockIntent.DeviceSecurityChecked(
                isDeviceSecure = isDeviceSecure(context),
                isBiometricAvailable = isBiometricAvailable(context)
            )
        )
    }

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                AppLockSideEffect.MoveTaskToBack -> activity?.moveTaskToBack(true)

                // 시스템 "터치 시 진동"이 꺼져 있으면 울리지 않는다
                AppLockSideEffect.PinRejected ->
                    haptic.performHapticFeedback(HapticFeedbackType.Reject)

                // 지문만 받는다. "PIN 입력" 버튼을 누르면(성공이 아닌 결과) 키패드로 돌아온다
                AppLockSideEffect.LaunchBiometric -> biometricLauncher.launch(
                    AuthenticationRequest.biometricRequest(
                        resources.getString(R.string.app_lock_biometric_title),
                        Fallback.CustomOption(
                            resources.getString(R.string.app_lock_biometric_use_pin)
                        )
                    ) { setMinStrength(Strength.Class3()) }
                )

                AppLockSideEffect.LaunchDeviceCredential -> {
                    val title = resources.getString(R.string.app_lock_credential_title)
                    val subtitle = resources.getString(R.string.app_lock_credential_subtitle)
                    // 휴대폰 잠금 단독 확인은 Android 11부터 된다. 그 아래는 시스템 확인 화면을 쓴다
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        credentialLauncher.launch(
                            AuthenticationRequest.credentialRequest(title) { setSubtitle(subtitle) }
                        )
                    } else {
                        val intent = confirmDeviceCredentialIntent(context, title, subtitle)
                        if (intent != null) {
                            legacyCredentialLauncher.launch(intent)
                        } else {
                            // 그사이 휴대폰 화면 잠금을 없앴다
                            viewModel.onIntent(AppLockIntent.DeviceCredentialResult(false))
                        }
                    }
                }

                AppLockSideEffect.OpenSecuritySettings -> openSecuritySettings(context)
            }
        }
    }

    AppLockScreen(state = state, onIntent = viewModel::onIntent)
}

/**
 * 앱 아이콘 → 앱 이름 → 안내 → 점 → 오류·대기 안내 → 키패드 → 지문 버튼·"PIN을 잊으셨나요?".
 * 가로 화면에서는 스크롤된다
 */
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
            // 새 PIN 정하기로 넘어가면 화면 읽기가 새 안내를 읽어 준다
            Text(
                text = stringResource(state.step.promptRes),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            PinDots(
                length = state.pinLength,
                filled = state.enteredCount,
                modifier = Modifier.padding(top = 8.dp)
            )
            PinStatusLine(
                isWorking = state.isWorking,
                lockRemainingSeconds = if (state.isLockedOut) state.lockRemainingSeconds else 0,
                message = state.message
            )
            PinPad(
                onDigit = { onIntent(AppLockIntent.DigitPressed(it)) },
                onDelete = { onIntent(AppLockIntent.DeletePressed) },
                enabled = state.isInputEnabled
            )
            if (state.isBiometricButtonVisible) {
                FilledTonalIconButton(
                    onClick = { onIntent(AppLockIntent.BiometricClicked) },
                    modifier = Modifier.size(56.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_fingerprint),
                        contentDescription = stringResource(R.string.settings_app_lock_biometric)
                    )
                }
            }
            if (state.isForgotPinVisible) {
                TextButton(onClick = { onIntent(AppLockIntent.ForgotPinClicked) }) {
                    Text(stringResource(R.string.app_lock_forgot_pin))
                }
            }
        }
    }

    if (state.isDeviceLockRequiredDialogVisible) {
        DeviceLockRequiredDialog(onIntent = onIntent)
    }
}

/** 휴대폰 화면 잠금이 없어 PIN을 잊었을 때 본인을 확인할 수 없다는 안내 */
@Composable
private fun DeviceLockRequiredDialog(onIntent: (AppLockIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onIntent(AppLockIntent.DeviceLockRequiredDialogDismissed) },
        title = { Text(stringResource(R.string.app_lock_device_lock_required_title)) },
        text = { Text(stringResource(R.string.app_lock_device_lock_required_text)) },
        confirmButton = {
            TextButton(onClick = { onIntent(AppLockIntent.OpenSecuritySettingsClicked) }) {
                Text(stringResource(R.string.settings_open_security_settings))
            }
        },
        dismissButton = {
            TextButton(onClick = { onIntent(AppLockIntent.DeviceLockRequiredDialogDismissed) }) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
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

private val AppLockStep.promptRes: Int
    get() = when (this) {
        AppLockStep.UNLOCK -> R.string.app_lock_prompt_unlock
        AppLockStep.NEW_PIN -> R.string.app_lock_prompt_new
        AppLockStep.CONFIRM_PIN -> R.string.app_lock_prompt_confirm
    }

@Preview(showBackground = true)
@Composable
private fun AppLockScreenPreview() {
    CashNoteTheme {
        AppLockScreen(
            state = AppLockUiState(
                isLoaded = true,
                isLocked = true,
                enteredCount = 2,
                isBiometricEnabled = true,
                isBiometricAvailable = true
            ),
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

@Preview(showBackground = true)
@Composable
private fun AppLockScreenNewPinPreview() {
    CashNoteTheme {
        AppLockScreen(
            state = AppLockUiState(
                isLoaded = true,
                isLocked = true,
                step = AppLockStep.NEW_PIN,
                message = AppLockPinMessage.Mismatch
            ),
            onIntent = {}
        )
    }
}
