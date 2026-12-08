package com.andrin.examcountdown.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.andrin.examcountdown.model.SchoolEvent
import com.andrin.examcountdown.model.SchoolEventType
import com.andrin.examcountdown.ui.theme.ExamCountdownTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StudyPlanSaveUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun waitsForStorageAndKeepsTheSamePlanAvailableAfterFailure() {
        val session = SchoolEvent(
            id = "sample-study", title = "Lineare Funktionen", type = SchoolEventType.INFO,
            startsAtEpochMillis = 2_000L, endsAtEpochMillis = 30_000L, isAllDay = false,
            location = null, description = null, source = "manual"
        )
        val saveState = StudyPlanSaveState()
        val attempts = mutableListOf<List<SchoolEvent>>()
        var completion: ((Boolean) -> Unit)? = null
        var confirmations = 0
        val submit = {
            saveState.save(listOf(session), { sessions, onSaved ->
                attempts.add(sessions)
                completion = onSaved
            }, { confirmations++ })
        }

        // Robolectric cannot attach the native dialog's Compose root; use the
        // same content and state in the activity window without the modal shell.
        compose.setContent {
            ExamCountdownTheme {
                Surface {
                    Column {
                        StudyPlanSaveError(saveState.failed)
                        StudyPlanSaveButton(saveState.saving, submit)
                    }
                }
            }
        }

        compose.onNodeWithText("Erstellen").performClick()
        compose.onNodeWithText("Wird gespeichert …").assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(0, confirmations)
            submit()
            assertEquals(listOf(session), attempts.single())
            checkNotNull(completion).invoke(false)
        }

        compose.onNodeWithText("Lern-Sessions nicht gespeichert. Versuche es erneut.").assertIsDisplayed()
        compose.onNodeWithText("Erstellen").assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(0, confirmations)
            assertEquals(2, attempts.size)
            assertEquals(attempts[0], attempts[1])
            checkNotNull(completion).invoke(true)
        }
        compose.runOnIdle { assertEquals(1, confirmations) }
    }
}
