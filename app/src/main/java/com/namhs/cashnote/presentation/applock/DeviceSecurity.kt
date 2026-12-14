package com.namhs.cashnote.presentation.applock

import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG

// 앱 잠금 설정과 잠금 화면이 함께 쓰는 휴대폰 보안 확인 (#150)

/** 휴대폰에 PIN·패턴·비밀번호 화면 잠금이 있다 */
internal fun isDeviceSecure(context: Context): Boolean =
    context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true

/**
 * 지문처럼 강한 생체인식을 지원하고 등록해 두었다.
 *
 * 사진으로 풀릴 수 있는 약한 얼굴 인식은 가족이 열지 못하게 한다는 앱 잠금의 목적에 맞지 않아 넣지 않는다
 */
internal fun isBiometricAvailable(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) ==
        BiometricManager.BIOMETRIC_SUCCESS

/**
 * Android 10 이하에서 휴대폰 잠금(PIN·패턴·비밀번호)으로 본인을 확인하는 시스템 화면.
 * 휴대폰 화면 잠금이 없으면 null이다.
 *
 * 생체인식 라이브러리의 휴대폰 잠금 단독 확인은 Android 11부터 되므로 그 아래에서만 쓴다
 */
internal fun confirmDeviceCredentialIntent(
    context: Context,
    title: String,
    description: String
): Intent? {
    val keyguard = context.getSystemService(KeyguardManager::class.java) ?: return null
    @Suppress("DEPRECATION")
    return keyguard.createConfirmDeviceCredentialIntent(title, description)
}

/** 휴대폰의 보안(화면 잠금) 설정. 일부 기기에서 열 수 없으면 설정 첫 화면을 연다 */
internal fun openSecuritySettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
    } catch (e: ActivityNotFoundException) {
        context.startActivity(Intent(Settings.ACTION_SETTINGS))
    }
}
