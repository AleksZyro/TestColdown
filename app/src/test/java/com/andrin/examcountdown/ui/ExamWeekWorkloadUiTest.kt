package com.andrin.examcountdown.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.ui.tabs.ExamsTabContent
import com.andrin.examcountdown.ui.tabs.state.ExamsTabUiState
import com.andrin.examcountdown.ui.theme.ExamCountdownTheme
import com.andrin.examcountdown.util.SchoolTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w320dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExamWeekWorkloadUiTest {
    @get:Rule val compose = createComposeRule()

    @After fun resetClock() = SchoolTime.resetNowProviderForTest()

    private fun show(dark: Boolean, simpleMode: Boolean) {
        val now = ZonedDateTime.of(2026, 3, 28, 18, 0, 0, 0, SchoolTime.schoolZone)
        SchoolTime.nowProvider = { now.toInstant().toEpochMilli() }
        val edge = now.plusDays(7).toInstant().toEpochMilli()
        val exams = listOf(
            Exam("past", "Heute schon vorbei", startsAtEpochMillis = now.minusHours(1).toInstant().toEpochMilli()),
            Exam("math", "Mathematik", startsAtEpochMillis = now.plusHours(1).toInstant().toEpochMilli()),
            Exam("german", "Deutsch", startsAtEpochMillis = edge),
            Exam("next-week", "Nächste Woche", startsAtEpochMillis = edge + 1)
        )
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                ExamCountdownTheme(darkTheme = dark) {
                    Surface(Modifier.fillMaxSize()) {
                        ExamsTabContent(ExamsTabUiState(
                            exams = exams,
                            simpleModeEnabled = simpleMode,
                            showSetupGuideCard = false
                        )) {}
                    }
                }
            }
        }
    }

    private fun assertWorkloadFullyVisible() {
        val message = "Nächste 7 Tage (alle Fächer): 2 Prüfungen"
        val workload = compose.onNodeWithText(message).assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        workload.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        assertEquals(message.length, layout.getLineEnd(layout.lineCount - 1))
        assertFalse(layout.hasVisualOverflow)
    }

    @Test fun workloadStaysVisibleInSimpleModeAtDoubleTextSize() {
        show(dark = true, simpleMode = true)
        assertWorkloadFullyVisible()
    }

    @Test fun headlineReportsAllUpcomingExamsEvenWhenSearchFiltersTheList() {
        show(dark = false, simpleMode = false)
        assertWorkloadFullyVisible()
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("Suchen"))
        compose.onNodeWithText("Suchen").performTextReplacement("Deutsch")
        list.performScrollToNode(hasText("1 Prüfung"))
        compose.onNodeWithText("1 Prüfung").assertIsDisplayed()
        list.performScrollToIndex(0)
        assertWorkloadFullyVisible()
    }
}
