package com.namhs.cashnote.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.namhs.cashnote.data.security.PinHasher
import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.domain.model.PinFailures
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** 실제 DataStore를 임시 파일에 만들어 앱 잠금 값을 읽고 쓴다 (#150) */
class AppLockRepositoryImplTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val file by lazy { File(temporaryFolder.root, "app_lock.preferences_pb") }

    private val dataStore: DataStore<Preferences> by lazy {
        PreferenceDataStoreFactory.create(scope = dataStoreScope, produceFile = { file })
    }

    // 실제 반복 횟수는 테스트에 느려 줄인다
    private val repository by lazy {
        AppLockRepositoryImpl(dataStore, PinHasher(iterations = 1_000))
    }

    @After
    fun tearDown() {
        dataStoreScope.cancel()
    }

    @Test
    fun settings_initiallyOff() = runTest {
        assertEquals(AppLockSettings(), repository.observeSettings().first())
        assertFalse(repository.matchesPin("1234"))
        assertEquals(PinFailures(), repository.getPinFailures())
    }

    @Test
    fun setPin_turnsOnAndMatchesOnlyThatPin() = runTest {
        repository.setPin("1234")

        assertEquals(AppLockSettings(enabled = true), repository.observeSettings().first())
        assertTrue(repository.matchesPin("1234"))
        assertFalse(repository.matchesPin("4321"))
    }

    @Test
    fun setPin_storesNoPlainPin() = runTest {
        repository.setPin("8264")

        val values = dataStore.data.first().asMap().values.map { it.toString() }
        assertTrue(values.none { it.contains("8264") })
        // 파일에도 원문이 없다
        assertFalse(String(file.readBytes(), Charsets.ISO_8859_1).contains("8264"))
    }

    @Test
    fun setPin_again_replacesPinAndClearsFailures() = runTest {
        repository.setPin("1234")
        repository.setPinFailures(PinFailures(5, Instant.parse("2026-12-14T10:00:30Z")))

        repository.setPin("5678")

        assertTrue(repository.matchesPin("5678"))
        assertFalse(repository.matchesPin("1234"))
        assertEquals(PinFailures(), repository.getPinFailures())
    }

    @Test
    fun pinFailures_roundTrip() = runTest {
        val failures = PinFailures(7, Instant.parse("2026-12-14T10:01:00.123Z"))

        repository.setPinFailures(failures)
        assertEquals(failures, repository.getPinFailures())

        repository.setPinFailures(PinFailures(2, lockedUntil = null))
        assertEquals(PinFailures(2, null), repository.getPinFailures())
    }

    @Test
    fun biometric_onlyWhileLockOn() = runTest {
        repository.setBiometricEnabled(true)
        assertFalse(repository.observeSettings().first().biometricEnabled)

        repository.setPin("1234")
        repository.setBiometricEnabled(true)
        assertEquals(
            AppLockSettings(enabled = true, biometricEnabled = true),
            repository.observeSettings().first()
        )
    }

    @Test
    fun clear_removesHashBiometricAndFailures() = runTest {
        repository.setPin("1234")
        repository.setBiometricEnabled(true)
        repository.setPinFailures(PinFailures(3, null))

        repository.clear()

        assertEquals(AppLockSettings(), repository.observeSettings().first())
        assertFalse(repository.matchesPin("1234"))
        assertEquals(PinFailures(), repository.getPinFailures())
        assertTrue(dataStore.data.first().asMap().isEmpty())
    }

    @Test
    fun corruptedHash_matchesNothing() = runTest {
        repository.setPin("1234")
        dataStore.edit { it[stringPreferencesKey("pin_salt")] = "%%% not base64 %%%" }

        assertFalse(repository.matchesPin("1234"))
    }
}
