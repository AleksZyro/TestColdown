package com.andrin.examcountdown.ui

import android.app.Application
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.andrin.examcountdown.model.TimetableLesson
import com.andrin.examcountdown.ui.tabs.TimetableTabContent
import com.andrin.examcountdown.ui.tabs.state.TimetableTabUiState
import com.andrin.examcountdown.ui.theme.ExamCountdownTheme
import com.andrin.examcountdown.util.SchoolTime
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.util.concurrent.atomic.AtomicLong

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TimetableClockUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun todayFilterMovesToTheNewZurichDateWithoutReloadingLessons() {
        val noon = LocalDate.now(SchoolTime.schoolZone).atTime(12, 0).atZone(SchoolTime.schoolZone)
        val midnight = noon.toLocalDate().plusDays(1).atStartOfDay(SchoolTime.schoolZone)
            .toInstant().toEpochMilli()
        val firstStart = noon.toInstant().toEpochMilli()
        val secondStart = midnight + 8 * 3_600_000L
        val lessons = listOf(
            TimetableLesson("first", "Fiktiver Vortag", "101", firstStart, firstStart + 3_600_000L),
            TimetableLesson("second", "Fiktiver Folgetag", "102", secondStart, secondStart + 3_600_000L)
        )
        val clock = AtomicLong(midnight - 100)
        SchoolTime.nowProvider = clock::get
        try {
            showLessons(lessons)
            compose.onNodeWithText("Filter").performClick()
            compose.onNodeWithText("Heute").performClick()
            compose.onNodeWithText("Schließen").performClick()
            compose.onNodeWithText("Fiktiver Vortag").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Fiktiver Folgetag").assertDoesNotExist()

            clock.set(midnight)
            compose.mainClock.advanceTimeBy(240)
            compose.onNodeWithText("Fiktiver Folgetag").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Fiktiver Vortag").assertDoesNotExist()
        } finally {
            SchoolTime.resetNowProviderForTest()
        }
    }

    @Test fun activeLessonMarkerAppearsAtStartAndDisappearsAtEnd() {
        val start = LocalDate.of(2026, 12, 7).atTime(8, 0).atZone(SchoolTime.schoolZone)
            .toInstant().toEpochMilli()
        val end = start + 3_600_000L
        val clock = AtomicLong(start - 100)
        SchoolTime.nowProvider = clock::get
        try {
            showLessons(listOf(TimetableLesson("start", "Fiktive Lektion", "101", start, end)))
            compose.onNodeWithText("Fiktive Lektion").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Jetzt").assertDoesNotExist()

            // Advance over the start and then over a later clock adjustment.
            clock.set(start)
            compose.mainClock.advanceTimeBy(240)
            compose.onNodeWithText("Jetzt").assertIsDisplayed()

            clock.set(end)
            compose.mainClock.advanceTimeBy(60_240)
            compose.onNodeWithText("Jetzt").assertDoesNotExist()
        } finally {
            SchoolTime.resetNowProviderForTest()
        }
    }

    @Test fun compactBlockDoesNotMarkTheBreakAsAnActiveLesson() {
        val date = LocalDate.of(2026, 12, 7)
        fun at(hour: Int, minute: Int) = date.atTime(hour, minute).atZone(SchoolTime.schoolZone)
            .toInstant().toEpochMilli()
        val firstEnd = at(8, 45)
        val secondStart = at(9, 0)
        val clock = AtomicLong(firstEnd - 100)
        SchoolTime.nowProvider = clock::get
        try {
            showLessons(listOf(
                TimetableLesson("first", "Maths", "101", at(8, 0), firstEnd),
                TimetableLesson("second", "Maths", "101", secondStart, at(9, 45))
            ))
            compose.onNodeWithText("Maths").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("2 Lektionen").assertIsDisplayed()
            compose.onNodeWithText("Jetzt").assertIsDisplayed()

            clock.set(firstEnd)
            compose.mainClock.advanceTimeBy(240)
            compose.onNodeWithText("Jetzt").assertDoesNotExist()

            compose.onNodeWithText("Woche").performScrollTo().performClick()
            compose.onNodeWithText("Nächste").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("09:00", substring = true).performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Jetzt").assertDoesNotExist()

            clock.set(secondStart - 100)
            compose.mainClock.advanceTimeBy(60_240)
            compose.onNodeWithText("Jetzt").assertDoesNotExist()
            clock.set(secondStart)
            compose.mainClock.advanceTimeBy(240)
            compose.onNodeWithText("Jetzt").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Nächste").assertDoesNotExist()
        } finally {
            SchoolTime.resetNowProviderForTest()
        }
    }

    @Test fun weekOverviewShowsAllSimultaneousLessonsWithoutCountingDuplicatesOrCancellations() {
        val date = LocalDate.of(2026, 12, 7)
        fun at(hour: Int, minute: Int) = date.atTime(hour, minute).atZone(SchoolTime.schoolZone)
            .toInstant().toEpochMilli()
        val clock = AtomicLong(at(8, 35))
        SchoolTime.nowProvider = clock::get
        try {
            val first = TimetableLesson("first", "Fiktive Mathematik", "101", at(8, 0), at(8, 45))
            val second = TimetableLesson("second", "Fiktive Physik", "102", at(8, 30), at(9, 0))
            val third = TimetableLesson("third", "Fiktive Biologie", "103", at(9, 15), at(10, 0))
            val fourth = TimetableLesson("fourth", "Fiktive Geschichte", "104", at(9, 15), at(10, 0))
            showLessons(listOf(first, second, second.copy(id = "duplicate"), third, fourth,
                fourth.copy(id = "cancelled", title = "Fiktiv abgesagt", isCancelledSlot = true)))
            compose.onNodeWithText("Woche").performScrollTo().performClick()
            compose.onNodeWithText("Jetzt & danach").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("2 Lektionen laufen gleichzeitig").assertIsDisplayed()
            compose.onAllNodesWithText("Jetzt").assertCountEquals(2)
            compose.onNodeWithText("2 Lektionen starten gleichzeitig").assertExists()
            compose.onAllNodesWithText("Nächste").assertCountEquals(2)
        } finally {
            SchoolTime.resetNowProviderForTest()
        }
    }

    private fun showLessons(lessons: List<TimetableLesson>) {
        compose.setContent {
            ExamCountdownTheme {
                Surface(Modifier.fillMaxSize()) {
                    TimetableTabContent(TimetableTabUiState(lessons = lessons)) {}
                }
            }
        }
    }
}
