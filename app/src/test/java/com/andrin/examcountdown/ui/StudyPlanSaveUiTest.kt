package com.andrin.examcountdown.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.ui.theme.ExamCountdownTheme
import java.time.Instant
import java.time.temporal.ChronoUnit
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
        val exam = Exam(
            id = "sample", title = "Lineare Funktionen", subject = "Mathematik",
            startsAtEpochMillis = Instant.now().plus(40, ChronoUnit.DAYS).toEpochMilli()
        )
        val attempts = mutableListOf<List<Long>>()
        var completion: ((Boolean) -> Unit)? = null
        var dismissals = 0

        compose.setContent {
            ExamCountdownTheme {
                PlanExamStudySessionsDialog(
                    exam = exam,
                    presentation = buildExamPresentation(exam),
                    onDismiss = { dismissals++ },
                    onSaveSessions = { sessions, onSaved ->
                        attempts.add(sessions.map { it.startsAtEpochMillis })
                        completion = onSaved
                    }
                )
            }
        }

        compose.onNodeWithText("Erstellen").performClick()
        compose.onNodeWithText("Wird gespeichert …").assertIsNotEnabled()
        compose.onNodeWithText("Abbrechen").assertIsNotEnabled()
        compose.runOnIdle {
            assertEquals(0, dismissals)
            assertEquals(10, attempts.single().size)
            checkNotNull(completion).invoke(false)
        }

        compose.onNodeWithText("Lern-Sessions nicht gespeichert. Versuche es erneut.").assertIsDisplayed()
        compose.onNodeWithText("Erstellen").assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(0, dismissals)
            assertEquals(2, attempts.size)
            assertEquals(attempts[0], attempts[1])
            checkNotNull(completion).invoke(true)
        }
        compose.runOnIdle { assertEquals(1, dismissals) }
    }
}
