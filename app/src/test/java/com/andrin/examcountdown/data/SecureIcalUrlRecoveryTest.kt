package com.andrin.examcountdown.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.io.IOException
import javax.crypto.AEADBadTagException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class SecureIcalUrlRecoveryTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val recovery = context.getSharedPreferences("synthetic-recovered-store", Context.MODE_PRIVATE)

    @Test
    fun authenticationFailureSwitchesToFreshEncryptedStoreAfterOpeningIt() {
        val calls = mutableListOf<String>()
        val result = openRecoverableCalendarPreferences(
            useRecovery = false,
            openOriginal = { throw IOException(AEADBadTagException()) },
            openRecovery = { calls += "open"; recovery },
            persistRecovery = { calls += "persist" }
        )

        assertSame(recovery, result.preferences)
        assertTrue(result.recovered)
        assertEquals(listOf("open", "persist"), calls)
    }

    @Test
    fun temporaryIoFailureLeavesTheOriginalStoreSelected() {
        assertThrows(IOException::class.java) {
            openRecoverableCalendarPreferences(
                useRecovery = false,
                openOriginal = { throw IOException("Temporary failure") },
                openRecovery = { error("Recovery must not open") },
                persistRecovery = { error("Recovery must not persist") }
            )
        }
    }

    @Test
    fun failedRecoveryDoesNotPersistTheSwitch() {
        assertThrows(IOException::class.java) {
            openRecoverableCalendarPreferences(
                useRecovery = false,
                openOriginal = { throw AEADBadTagException() },
                openRecovery = { throw IOException("Recovery failed") },
                persistRecovery = { error("Recovery must not persist") }
            )
        }
    }
}
