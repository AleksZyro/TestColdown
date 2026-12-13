package com.andrin.examcountdown.ui

import android.app.Application
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppLockLifecycleUiTest {
    @get:Rule val compose = createComposeRule()

    private class ScreenOwner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }

    private val owner = ScreenOwner()
    private val session = AppLockLifecycle()
    private var now = 1_000L

    @Test
    fun immediateLockAllowsDocumentResultsButLocksOnOrdinaryReturn() {
        setScreen(graceMillis = 0)
        repeat(2) {
            compose.runOnIdle {
                session.launchDocument {}
                owner.lifecycle.currentState = Lifecycle.State.CREATED
                now += 60_000
                session.documentResultReceived()
                owner.lifecycle.currentState = Lifecycle.State.RESUMED
            }
            compose.onNodeWithText("Inhalt").assertIsDisplayed()
        }

        backgroundAndReturn(afterMillis = 0)
        compose.onNodeWithText("App entsperren").assertIsDisplayed()
    }

    @Test
    fun graceExpiresAtTheConfiguredBoundary() {
        setScreen(graceMillis = 30_000)
        backgroundAndReturn(afterMillis = 29_999)
        compose.onNodeWithText("Inhalt").assertIsDisplayed()
        backgroundAndReturn(afterMillis = 30_000)
        compose.onNodeWithText("App entsperren").assertIsDisplayed()
    }

    @Test
    fun returningWithoutAnOutstandingDocumentResultRequiresUnlock() {
        setScreen(graceMillis = 0)
        compose.runOnIdle { session.launchDocument {} }
        backgroundAndReturn(afterMillis = 1)
        compose.onNodeWithText("App entsperren").assertIsDisplayed()
    }

    @Test
    fun protectedContentIsAbsentUntilLockSettingsLoadAndTheSessionUnlocks() {
        val loaded = mutableStateOf(false)
        val initialized = mutableStateOf(false)
        val unlocked = mutableStateOf(false)
        compose.setContent {
            val visible = AppLockContentGate(loaded.value, true, initialized.value, unlocked.value) {
                Text("App entsperren")
            }
            if (visible) Text("Vertrauliche Prüfung")
        }

        compose.onNodeWithText("Vertrauliche Prüfung", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { loaded.value = true }
        compose.onNodeWithText("Vertrauliche Prüfung", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { initialized.value = true }
        compose.onNodeWithText("App entsperren").assertIsDisplayed()
        compose.onNodeWithText("Vertrauliche Prüfung", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { unlocked.value = true }
        compose.onNodeWithText("Vertrauliche Prüfung").assertIsDisplayed()
    }

    private fun setScreen(graceMillis: Long) {
        compose.runOnUiThread {
            session.isUnlocked = true
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
        }
        compose.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                ObserveAppLockLifecycle(session, graceMillis, { session.isUnlocked = false }, clock = { now })
                Text(if (session.isUnlocked) "Inhalt" else "App entsperren")
            }
        }
    }

    private fun backgroundAndReturn(afterMillis: Long) {
        compose.runOnIdle {
            owner.lifecycle.currentState = Lifecycle.State.CREATED
            now += afterMillis
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
        }
    }
}
