package com.andrin.examcountdown.ui

import android.content.Context
import android.app.Application
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.test.core.app.ApplicationProvider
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

    @Test fun restoredRowsUseFreshIdsWhenAddingAndDeleting() {
        val storage = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("grade_calculator", Context.MODE_PRIVATE)
        storage.edit().putString(
            "rows",
            "[{\"id\":3,\"grade\":\"\",\"weight\":\"1\",\"category\":\"Allgemein\"}]"
        ).commit()

        compose.setContent { ExamCountdownTheme { GradeCalculatorScreen() } }
        compose.waitForIdle()
        compose.onNodeWithText("Note hinzufügen").performClick()
        compose.onNodeWithText("Note 4").assertExists()
        compose.onNodeWithContentDescription("Notenzeile 4 löschen").performClick()
        compose.onNodeWithText("Note 3").assertExists()

        storage.edit().clear().commit()
    }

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

    @Test fun exactWeightedBoundaryShowsTheAverageThresholdNotAPassingVerdict() {
        compose.setContent { ExamCountdownTheme { GradeCalculatorScreen() } }
        compose.onAllNodesWithText("Note")[0].performScrollTo().performTextReplacement("1")
        compose.onAllNodesWithText("Note")[1].performScrollTo().performTextReplacement("4,1")
        compose.onAllNodesWithText("Gewicht")[1].performScrollTo().performTextReplacement("30")
        compose.onNodeWithText("Schnitt mindestens 4.0").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Bestanden", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test fun belowThresholdShowsTheAverageWithoutADeclarationOfFailure() {
        compose.setContent { ExamCountdownTheme { GradeCalculatorScreen() } }
        compose.onAllNodesWithText("Note")[0].performScrollTo().performTextReplacement("3,5")
        compose.onNodeWithText("Schnitt unter 4.0").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Bestanden", substring = true, ignoreCase = true).assertCountEquals(0)
    }

    @Test fun roundedAverageJustBelowTheThresholdExplainsTheDifference() {
        compose.setContent { ExamCountdownTheme { GradeCalculatorScreen() } }
        compose.onAllNodesWithText("Note")[0].performScrollTo().performTextReplacement("3,999")
        compose.onNodeWithText("Gerundet 4.00 · ungerundet unter 4.0").performScrollTo().assertIsDisplayed()
    }

    @Test fun highPrecisionGradeBelowTheThresholdDoesNotCountAsFour() {
        compose.setContent { ExamCountdownTheme { GradeCalculatorScreen() } }
        compose.onAllNodesWithText("Note")[0].performScrollTo().performTextReplacement("3,9999999999999999")
        compose.onNodeWithText("Gerundet 4.00 · ungerundet unter 4.0").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Schnitt mindestens 4.0").assertCountEquals(0)
    }

    @Test fun decimalJustAboveSixIsNotAcceptedAsTheTopGrade() {
        compose.setContent { ExamCountdownTheme { GradeCalculatorScreen() } }
        compose.onAllNodesWithText("Note")[0].performScrollTo().performTextReplacement("6,0000000000000001")
        compose.onNodeWithText("Korrigiere die markierten Notenzeilen, damit alle Noten in den Schnitt einfliessen.")
            .performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("Schnitt mindestens 4.0").assertCountEquals(0)
    }
}
