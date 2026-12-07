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
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.ui.tabs.ExamsTabContent
import com.andrin.examcountdown.ui.tabs.events.ExamsTabEvent
import com.andrin.examcountdown.ui.tabs.state.ExamsTabUiState
import com.andrin.examcountdown.ui.theme.ExamCountdownTheme
import com.andrin.examcountdown.util.SchoolTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w320dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExamsTabSyncErrorUiTest {
    @get:Rule val compose = createComposeRule()
    private val events = mutableListOf<ExamsTabEvent>()
    private val list get() = compose.onNode(hasScrollToIndexAction())

    private fun show(exams: List<Exam>, error: String, dark: Boolean) {
        var state by mutableStateOf(ExamsTabUiState(
            exams = exams, hasIcalUrl = true, hasSyncedOnce = true,
            lastSyncError = error, showSetupGuideCard = true
        ))
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                ExamCountdownTheme(darkTheme = dark) {
                    Surface(Modifier.fillMaxSize()) {
                        ExamsTabContent(state) { event ->
                            events.add(event)
                            if (event == ExamsTabEvent.HideSetupGuide) {
                                state = state.copy(showSetupGuideCard = false)
                            }
                        }
                    }
                }
            }
        }
    }

    // Inspect the actual LazyColumn keys so offscreen cards still count at 200% text.
    private fun indexOf(key: String) = list.fetchSemanticsNode().config[SemanticsProperties.IndexForKey](key)

    private fun click(label: String) {
        list.performScrollToNode(hasText(label))
        compose.onNodeWithText(label).performScrollTo().assertIsDisplayed().performClick()
    }

    @Test fun populatedListShowsOneRetryAndOneDiagnosticsEntry() {
        val exam = Exam("synthetic-exam", "Lineare Funktionen",
            startsAtEpochMillis = SchoolTime.nowMillis() + 86_400_000L)
        show(listOf(exam), "Zeitüberschreitung beim Abruf", dark = false)

        assertTrue(indexOf("setup-guide") >= 0)
        assertEquals("Do not add another error card below the visible guide", -1, indexOf("sync-issue"))
        click("Erneut versuchen")
        click("Diagnose öffnen")
        compose.runOnIdle {
            assertEquals(listOf(ExamsTabEvent.RefreshNow, ExamsTabEvent.OpenSyncDiagnostics), events)
        }
    }

    @Test fun emptyListOffersRepairAndKeepsDiagnosticsAfterHidingTheGuide() {
        show(emptyList(), "HTTP-410: Der gespeicherte Link ist abgelaufen.", dark = true)

        assertTrue(indexOf("setup-guide-empty") >= 0)
        assertEquals("Do not add another error card below the empty-list guide", -1, indexOf("sync-issue-empty"))
        click("Link reparieren")
        click("Erneut versuchen")
        click("Diagnose öffnen")
        click("Nicht mehr anzeigen")
        assertEquals(-1, indexOf("setup-guide-empty"))
        assertTrue(indexOf("sync-issue-empty") >= 0)
        click("Diagnose öffnen")

        compose.runOnIdle {
            assertEquals(listOf(ExamsTabEvent.OpenIcalImport, ExamsTabEvent.RefreshNow, ExamsTabEvent.OpenSyncDiagnostics,
                ExamsTabEvent.HideSetupGuide, ExamsTabEvent.OpenSyncDiagnostics), events)
        }
    }
}
