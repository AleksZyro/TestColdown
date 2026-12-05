package com.andrin.examcountdown.ui

import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.andrin.examcountdown.ui.theme.ExamCountdownTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-mdpi", application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GradeCategoryUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun theCalculatorShowsOneCategoryAverageForEquivalentNames() {
        compose.setContent { ExamCountdownTheme { GradeCalculatorScreen() } }
        compose.onNodeWithText("Kategorien").performScrollTo().performClick()
        compose.onAllNodesWithText("Kategorie")[0].performScrollTo().performTextReplacement("Tests")
        compose.onAllNodesWithText("Kategorie")[1].performScrollTo().performTextReplacement(" tests ")
        compose.onAllNodesWithText("Note")[0].performScrollTo().performTextReplacement("4")
        compose.onAllNodesWithText("Note")[1].performScrollTo().performTextReplacement("6")
        compose.onNodeWithText("Fertig").performScrollTo().performClick()

        compose.onAllNodesWithText("Tests:", substring = true, ignoreCase = true).assertCountEquals(1)
    }
}
