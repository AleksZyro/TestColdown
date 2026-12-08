package com.andrin.examcountdown.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.ui.tabs.ExamCard
import com.andrin.examcountdown.ui.tabs.NextExamHero
import com.andrin.examcountdown.ui.theme.ExamCountdownTheme
import com.andrin.examcountdown.util.SchoolTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w320dp-h800dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExamDeleteAccessibilityUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun deletionActionsIdentifyEvenExamsWithTheSameTitle() {
        val now = SchoolTime.nowMillis()
        val next = Exam("synthetic-hero", "Kapiteltest", "Mathematik", startsAtEpochMillis = now + 86_400_000L)
        val later = Exam("synthetic-row", "Kapiteltest", "Informatik", startsAtEpochMillis = now + 172_800_000L)
        val choices = mutableListOf<String>()
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f, 2f)) {
                ExamCountdownTheme(darkTheme = true) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        NextExamHero(
                            sectionTitle = "Nächste Prüfung",
                            exam = next,
                            presentation = buildExamPresentation(next),
                            now = now,
                            collisions = emptyList(),
                            onPlanStudy = {},
                            onEdit = null,
                            onDelete = { choices.add(next.id) }
                        )
                        ExamCard(later, buildExamPresentation(later), now, emptyList(), {}, onEdit = null,
                            onDelete = { choices.add(later.id) })
                    }
                }
            }
        }

        compose.onNodeWithContentDescription(
            "Prüfung löschen: Kapiteltest, Mathematik", substring = true
        ).assertHasClickAction().performScrollTo().performClick()
        compose.onNodeWithContentDescription(
            "Prüfung löschen: Kapiteltest, Informatik", substring = true
        ).assertHasClickAction().performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(next.id, later.id), choices) }
    }
}
