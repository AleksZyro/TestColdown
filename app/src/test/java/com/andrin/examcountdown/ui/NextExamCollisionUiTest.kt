package com.andrin.examcountdown.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.model.TimetableLesson
import com.andrin.examcountdown.ui.tabs.ExamsTabContent
import com.andrin.examcountdown.ui.tabs.state.ExamsTabUiState
import com.andrin.examcountdown.ui.theme.ExamCountdownTheme
import com.andrin.examcountdown.util.SchoolTime
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Tests the real exam list using a fictitious school timetable. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w320dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NextExamCollisionUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun nextExamShowsTheConflictEvenAtLargeTextAndHonoursSimpleMode() {
        val starts = SchoolTime.nowMillis() + 86_400_000L
        val upcoming = Exam("synthetic-exam", "Lineare Funktionen", "Mathematik",
            startsAtEpochMillis = starts)
        val overlappingLesson = TimetableLesson(
            "synthetic-lesson", "Informatik: Datenmodelle", startsAtEpochMillis = starts - 900_000L,
            endsAtEpochMillis = starts + 1_800_000L
        )
        var state by mutableStateOf(ExamsTabUiState(
            exams = listOf(upcoming), lessons = listOf(overlappingLesson),
            showCollisionBadges = true, simpleModeEnabled = false, showSetupGuideCard = false
        ))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                ExamCountdownTheme(darkTheme = true) {
                    Surface(Modifier.fillMaxSize()) {
                        ExamsTabContent(state) {}
                    }
                }
            }
        }

        compose.onNodeWithText("Nächste Prüfung", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Kollision mit Lektion", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Kollision Lektion: Informatik: Datenmodelle", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Lernen planen").performScrollTo().assertIsDisplayed()

        compose.runOnIdle { state = state.copy(simpleModeEnabled = true) }
        compose.onNodeWithText("Nächste Prüfung", useUnmergedTree = true)
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Kollision mit Lektion", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Lernen planen").performScrollTo().assertIsDisplayed()
    }
}
