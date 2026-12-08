package com.andrin.examcountdown.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.ui.tabs.ExamsTabContent
import com.andrin.examcountdown.ui.tabs.events.ExamsTabEvent
import com.andrin.examcountdown.ui.tabs.state.ExamsTabUiState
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
class ManualExamEditUiTest {
    @get:Rule val compose = createComposeRule()
    private val exam = Exam(
        id = "manual", title = "Lineare Funktionen", subject = "Mathematik",
        startsAtEpochMillis = System.currentTimeMillis() + 86_400_000L
    )

    private fun show(displayedExam: Exam = exam, onEvent: (ExamsTabEvent) -> Unit = {}) {
        compose.setContent {
            ExamCountdownTheme(darkTheme = true) {
                Surface(Modifier.fillMaxSize()) {
                    ExamsTabContent(
                        state = ExamsTabUiState(exams = listOf(displayedExam), showSetupGuideCard = false),
                        onEvent = onEvent
                    )
                }
            }
        }
    }

    @Test fun manualExamHasAnAccessibleEditActionThatRoutesTheCorrectExam() {
        var edit: Exam? = null
        show(onEvent = { edit = (it as? ExamsTabEvent.EditExam)?.exam })
        compose.onNodeWithContentDescription("Prüfung «Lineare Funktionen» bearbeiten")
            .assertIsDisplayed().performClick()
        assertEquals(exam, edit)
    }

    @Test fun calendarExamDoesNotOfferAnEditAction() {
        show(displayedExam = exam.copy(id = "ical:sample"))
        compose.onNodeWithText(exam.title).assertIsDisplayed()
        compose.onNodeWithContentDescription("Prüfung «Lineare Funktionen» bearbeiten").assertDoesNotExist()
    }

}
