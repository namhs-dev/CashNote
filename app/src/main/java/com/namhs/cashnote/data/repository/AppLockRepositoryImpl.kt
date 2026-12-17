package com.namhs.cashnote.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.namhs.cashnote.data.security.PinHash
import com.namhs.cashnote.data.security.PinHasher
import com.namhs.cashnote.di.AppLockDataStore
import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.domain.model.PinFailures
import com.namhs.cashnote.domain.repository.AppLockRepository
import java.time.Instant
import java.util.Base64
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * 앱 잠금 설정과 PIN 해시를 설정 DataStore와 다른 파일(`app_lock.preferences_pb`)에 저장한다 (#150).
 *
 * 자동 백업 규칙(backup_rules.xml·data_extraction_rules.xml)은 적어 둔 파일만 백업하므로
 * 이 파일은 자동 백업·기기 이전에서 빠진다. 백업 파일(SettingsBackupDto)에도 넣지 않는다.
 * PIN 해시가 있으면 잠금이 켜진 것으로 본다.
 */
class AppLockRepositoryImpl @Inject constructor(
    @AppLockDataStore private val dataStore: DataStore<Preferences>,
    private val pinHasher: PinHasher
) : AppLockRepository {
    override fun observeSettings(): Flow<AppLockSettings> = dataStore.data
        .map { preferences ->
            val enabled = preferences[PIN_HASH] != null
            AppLockSettings(
                enabled = enabled,
                biometricEnabled = enabled && preferences[BIOMETRIC_ENABLED] == true
            )
        }
        .distinctUntilChanged()

    override suspend fun setPin(pin: String) {
        // 해시는 일부러 느리게 만든 계산이라 메인 스레드에서 하지 않는다
        val hashed = withContext(Dispatchers.Default) { pinHasher.hash(pin) }
        dataStore.edit { preferences ->
            preferences[PIN_HASH] = hashed.hash.toBase64()
            preferences[PIN_SALT] = hashed.salt.toBase64()
            preferences[PIN_ITERATIONS] = hashed.iterations
            preferences[PIN_ALGORITHM] = hashed.algorithm
            preferences.remove(FAILED_COUNT)
            preferences.remove(LOCKED_UNTIL)
        }
    }

    override suspend fun matchesPin(pin: String): Boolean {
        val stored = storedPinHash() ?: return false
        return withContext(Dispatchers.Default) { pinHasher.verify(pin, stored) }
    }

    override suspend fun setBiometricEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            if (preferences[PIN_HASH] == null) return@edit
            preferences[BIOMETRIC_ENABLED] = enabled
        }
    }

    override suspend fun getPinFailures(): PinFailures {
        val preferences = dataStore.data.first()
        return PinFailures(
            count = preferences[FAILED_COUNT] ?: 0,
            lockedUntil = preferences[LOCKED_UNTIL]?.let(Instant::ofEpochMilli)
        )
    }

    override suspend fun setPinFailures(failures: PinFailures) {
        dataStore.edit { preferences ->
            if (failures.count > 0) {
                preferences[FAILED_COUNT] = failures.count
            } else {
                preferences.remove(FAILED_COUNT)
            }
            val lockedUntil = failures.lockedUntil
            if (lockedUntil != null) {
                preferences[LOCKED_UNTIL] = lockedUntil.toEpochMilli()
            } else {
                preferences.remove(LOCKED_UNTIL)
            }
        }
    }

    override suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    // 저장값 일부가 빠졌거나 깨졌으면 확인할 수 없으므로 null(어떤 PIN도 맞지 않음)로 본다
    private suspend fun storedPinHash(): PinHash? {
        val preferences = dataStore.data.first()
        val hash = preferences[PIN_HASH] ?: return null
        val salt = preferences[PIN_SALT] ?: return null
        return try {
            PinHash(
                hash = hash.fromBase64(),
                salt = salt.fromBase64(),
                iterations = preferences[PIN_ITERATIONS] ?: return null,
                algorithm = preferences[PIN_ALGORITHM] ?: return null
            )
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun ByteArray.toBase64(): String = Base64.getEncoder().encodeToString(this)

    private fun String.fromBase64(): ByteArray = Base64.getDecoder().decode(this)

    private companion object {
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val PIN_ITERATIONS = intPreferencesKey("pin_iterations")
        val PIN_ALGORITHM = stringPreferencesKey("pin_algorithm")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val FAILED_COUNT = intPreferencesKey("failed_count")

        /** 대기 끝 시각. epoch 밀리초 */
        val LOCKED_UNTIL = longPreferencesKey("locked_until")
    }
}
