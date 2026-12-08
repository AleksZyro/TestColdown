package com.andrin.examcountdown.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.ui.theme.ExamCountdownTheme
import com.andrin.examcountdown.util.SchoolTime
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w430dp-h1300dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AgendaDayRolloverUiTest {
    @get:Rule val compose = createComposeRule()

    private val firstDay = LocalDate.of(2026, 12, 31)
    private val secondDay = firstDay.plusDays(1)
    private val midnight = secondDay.atStartOfDay(SchoolTime.schoolZone).toInstant().toEpochMilli()
    private val clock = AtomicLong(midnight - 100)

    @After
    fun resetClock() {
        SchoolTime.resetNowProviderForTest()
    }

    private fun showAgenda(owner: LifecycleOwner? = null) {
        SchoolTime.nowProvider = clock::get
        val exam = Exam(id = "agenda-rollover-example", title = "Beispielprüfung", startsAtEpochMillis = midnight + 9 * 3_600_000)
        compose.setContent {
            val screen: @Composable () -> Unit = {
                ExamCountdownTheme(darkTheme = false) {
                    Surface(Modifier.fillMaxSize()) {
                        EventsTimelineContent(
                            exams = listOf(exam),
                            lessons = emptyList(),
                            events = emptyList(),
                            hasIcalUrl = true,
                            importEventsEnabled = false,
                            onOpenIcalImport = {},
                            onEnableEventsImportAndSync = {},
                            onAddCustomEvents = {},
                            onDeleteCustomEvent = {},
                            onUpdateCustomEvent = {}
                        )
                    }
                }
            }
            if (owner == null) {
                screen()
            } else {
                CompositionLocalProvider(LocalLifecycleOwner provides owner, content = screen)
            }
        }
    }

    private fun crossMidnight() {
        compose.mainClock.autoAdvance = false
        clock.set(midnight)
        compose.mainClock.advanceTimeBy(240)
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    @Test
    fun dayViewKeepsSelectedDateAndOffersTheNewToday() {
        val dateFormat = DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy", Locale.GERMAN)
        showAgenda()
        compose.onNodeWithText("Tag").performClick()
        compose.onNodeWithText(firstDay.format(dateFormat)).assertIsDisplayed()
        compose.onNodeWithText("Heute").assertDoesNotExist()

        crossMidnight()

        compose.onNodeWithText(firstDay.format(dateFormat)).assertIsDisplayed()
        compose.onNodeWithText("Heute").assertIsDisplayed().performClick()
        compose.onNodeWithText(secondDay.format(dateFormat)).assertIsDisplayed()
        compose.onNodeWithText("Heute").assertDoesNotExist()
    }

    @Test
    fun monthViewTodaySelectsTheNewDateWithoutResettingTheView() {
        val dateFormat = DateTimeFormatter.ofPattern("EEE, dd.MM.", Locale.GERMAN)
        showAgenda()
        compose.onNodeWithText(firstDay.format(dateFormat)).assertIsDisplayed()

        crossMidnight()

        compose.onNodeWithText(firstDay.format(dateFormat)).assertIsDisplayed()
        compose.onNodeWithText("Heute").assertIsDisplayed().performClick()
        compose.onNodeWithText(secondDay.format(dateFormat)).assertIsDisplayed()
    }

    @Test
    fun wakingFromBackgroundRecomputesTodayInsteadOfWaitingForTheOldTimer() {
        val owner = object : LifecycleOwner {
            val registry = LifecycleRegistry(this)
            override val lifecycle: Lifecycle get() = registry
        }
        compose.runOnUiThread { owner.registry.currentState = Lifecycle.State.STARTED }
        try {
            showAgenda(owner)
            compose.onNodeWithText("Tag").performClick()
            compose.onNodeWithText("Heute").assertDoesNotExist()
            compose.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED }
            // No virtual midnight tick is required: returning to the foreground reads the wall clock.
            compose.runOnIdle {
                clock.set(midnight + 4 * 3_600_000)
                owner.registry.currentState = Lifecycle.State.STARTED
            }
            compose.onNodeWithText("Heute").assertIsDisplayed().performClick()
            val dateFormat = DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy", Locale.GERMAN)
            compose.onNodeWithText(secondDay.format(dateFormat)).assertIsDisplayed()
        } finally {
            compose.runOnIdle { owner.registry.currentState = Lifecycle.State.DESTROYED }
        }
    }
}
