package com.andrin.examcountdown.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GradeNumberPolicyTest {
    @Test fun acceptsGermanAndDecimalPointInput() {
        assertEquals(5.25, parseGradeNumber(" 5,25 ")!!, 0.0)
        assertEquals(5.25, parseGradeNumber("5.25")!!, 0.0)
    }

    @Test fun rejectsInvalidAndNonFiniteNumbers() {
        listOf("", "fünf", "NaN", "Infinity", "-Infinity", "1e999").forEach {
            assertNull(parseGradeNumber(it))
        }
    }

    @Test fun schoolGradesRespectBothScaleBoundaries() {
        assertEquals(1.0, parseSchoolGrade("1")!!, 0.0)
        assertEquals(6.0, parseSchoolGrade("6,0")!!, 0.0)
        listOf("0", "6.01", "-2", "fünf", "1e308").forEach { assertNull(parseSchoolGrade(it)) }
    }

    @Test fun weightsArePositiveAndFinite() {
        assertEquals(0.5, parsePositiveGradeNumber("0,5")!!, 0.0)
        listOf("0", "-1", "", "Infinity").forEach { assertNull(parsePositiveGradeNumber(it)) }
    }

    @Test fun largeWeightsCannotTurnAValidAverageIntoNaN() {
        assertEquals(4.0, weightedGradeAverage(listOf(2.0 to 1e308, 6.0 to 1e308))!!, 0.0)
        assertEquals(5.0, weightedGradeAverage(listOf(2.0 to 1.0, 6.0 to 3.0))!!, 1e-12)
        assertNull(weightedGradeAverage(emptyList()))
    }

    @Test fun nextGradeNeverRoundsTheMinimumDown() {
        // An exact 4.004 minimum would have been displayed as 4.00.
        val result = minimumNextGrade(listOf(4.496 to 1.0), 4.25, 1.0)
        assertEquals("4,01", formatMinimum(result))
    }

    @Test fun exactGradeAndLargeWeightsAreHandledAsDecimals() {
        assertEquals("6,00", formatMinimum(minimumNextGrade(listOf(2.0 to 0.3), 4.0, 0.3)))
        assertEquals("4,00", formatMinimum(minimumNextGrade(listOf(4.0 to 1e308), 4.0, 1e-308)))
    }

    @Test fun targetPointsOnlyRoundUpAndNeverExceedMaximum() {
        assertEquals("66,67", formatMinimum(minimumPointsForGrade(4.3332, 1.0, 6.0, 100.0)))
        assertEquals("37,50", formatMinimum(minimumPointsForGrade(4.0, 1.0, 5.0, 50.0)))
        assertEquals("12,345", formatMinimum(minimumPointsForGrade(6.0, 1.0, 6.0, 12.345)))
    }
}
