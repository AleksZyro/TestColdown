package com.andrin.examcountdown.data

import android.app.Application
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import java.security.MessageDigest
import java.util.Base64
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
class ExamRepositoryTest {
    private val data = ExamAndStudySnapshotTest.RecordingDataStore()
    private val repository = ExamRepository(ApplicationProvider.getApplicationContext<Application>(), data)
    private val pin = "1234"
    private val hashKey = stringPreferencesKey("app_lock_pin_hash")
    private val attemptsKey = longPreferencesKey("app_lock_failed_attempts")
    private val lockedUntilKey = longPreferencesKey("app_lock_lock_until_ms")

    @Test
    fun legacyPinHashMigratesOnlyOnSuccessfulVerification() = runBlocking {
        val salt = ByteArray(16) { it.toByte() }
        val legacyHash = MessageDigest.getInstance("SHA-256").run {
            update(salt)
            Base64.getEncoder().encodeToString(digest(pin.toByteArray(Charsets.UTF_8)))
        }
        data.edit {
            it[booleanPreferencesKey("app_lock_enabled")] = true
            it[stringPreferencesKey("app_lock_pin_salt")] = Base64.getEncoder().encodeToString(salt)
            it[hashKey] = legacyHash
        }

        assertFalse(repository.verifyAppLockPin("0000"))
        assertEquals(legacyHash, data.data.first()[hashKey])
        assertTrue(repository.verifyAppLockPin(pin))
        val updatedHash = data.data.first()[hashKey]
        assertTrue(updatedHash.orEmpty().startsWith("v2:"))
        assertTrue(repository.verifyAppLockPin(pin))
        assertEquals(updatedHash, data.data.first()[hashKey])
    }

    @Test
    fun fiveFailuresLockEvenTheCorrectPinUntilTheLockExpires() = runBlocking {
        repository.enableAppLockWithPin(pin)
        repeat(4) {
            val result = repository.verifyAppLockPinDetailed("0000")
            assertFalse(result.success)
            assertEquals(0L, result.lockoutRemainingMillis)
        }
        val result = repository.verifyAppLockPinDetailed("0000")
        assertEquals(30_000L, result.lockoutRemainingMillis)
        val blocked = repository.verifyAppLockPinDetailed(pin)
        assertFalse(blocked.success)
        assertTrue(blocked.lockoutRemainingMillis in 1..30_000L)
        assertEquals(5L, data.data.first()[attemptsKey])

        data.edit { it[lockedUntilKey] = System.currentTimeMillis() - 1 }
        assertTrue(repository.verifyAppLockPin(pin))
        assertEquals(0L, data.data.first()[attemptsKey])
        assertNull(data.data.first()[lockedUntilKey])
    }

    @Test
    fun graceDefaultsToImmediatelyAndIsReadBackFromPreferences() = runBlocking {
        assertEquals(0L, repository.appLockGraceMillisFlow.first())
        repository.setAppLockGraceMillis(30_000L)
        val reopened = ExamRepository(ApplicationProvider.getApplicationContext<Application>(), data)
        assertEquals(30_000L, reopened.appLockGraceMillisFlow.first())
    }
}
