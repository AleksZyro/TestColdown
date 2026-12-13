package com.andrin.examcountdown.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test

class GradeNumberPolicyTest {
    @Test
    fun customScalesAcceptTheirEndpointsAndUseTheirOwnPassingGrade() {
        val points = checkNotNull(parseGradeScale("0", "15", "7,5"))
        assertEquals(0.0, parseSchoolGrade("0", points)!!, 0.0)
        assertEquals(15.0, parseSchoolGrade("15", points)!!, 0.0)
        assertNull(parseSchoolGrade("15.0001", points))
        assertNull(parseSchoolGrade("-0.01", points))
        assertEquals(true, weightedGradeMeetsThreshold(listOf(0.toBigDecimal() to 1.toBigDecimal(), 15.toBigDecimal() to 1.toBigDecimal()), points.passing))

        val ten = checkNotNull(parseGradeScale("1", "10", "6"))
        assertEquals(8.25, parseSchoolGrade("8,25", ten)!!, 0.0)
        assertNull(parseGradeScale("10", "1", "6"))
        assertNull(parseGradeScale("1", "10", "11"))
    }

    @Test
    fun averagingLargeFiniteGradesDoesNotOverflow() {
        val values = listOf(1.1e308 to 1.0, 1.3e308 to 1.0)
        assertEquals(1.2e308, weightedGradeAverage(values)!!, 1e293)
    }
    @Test fun acceptsGermanAndDecimalPointInput() {
        assertEquals(5.25, parseGradeNumber(" 5,25 ")!!, 0.0)
        assertEquals(5.25, parseGradeNumber("5.25")!!, 0.0)
    }

    @Test fun acceptsSwissThousandsSeparatorsWithoutGuessingMalformedGroups() {
        listOf("1'234.5", "1’234,5", "1 234,5", "1 234.5", "1 234.5").forEach {
            assertEquals(1234.5, parseGradeNumber(it)!!, 0.0)
        }
        assertEquals(1_234_567.89, parseGradeNumber("1’234’567,89")!!, 0.0)
        listOf("12'34", "1’00", "4 50", "1’234,5’0", "1,234.50").forEach {
            assertNull(parseGradeNumber(it))
        }
        assertEquals(1.234, parseGradeNumber("1.234")!!, 0.0)
        assertNull(parseSchoolGrade("1’000"))
    }

    @Test fun rejectsInvalidAndNonFiniteNumbers() {
        listOf("", "fünf", "NaN", "Infinity", "-Infinity", "1e999").forEach {
            assertNull(parseGradeNumber(it))
        }
    }

    @Test fun acceptsOnlyOrdinaryDecimalTextInTheCalculator() {
        listOf("0x1p2", "4f", "4.5d", "4e0", "1_000").forEach {
            assertNull(parseGradeNumber(it))
        }
        assertEquals(4.0, parseGradeNumber("4,")!!, 0.0)
        assertEquals(0.5, parsePositiveGradeNumber(",5")!!, 0.0)
    }

    @Test fun schoolGradesRespectBothScaleBoundaries() {
        assertEquals(1.0, parseSchoolGrade("1")!!, 0.0)
        assertEquals(6.0, parseSchoolGrade("6,0")!!, 0.0)
        listOf("0", "6.01", "-2", "fünf", "1e308").forEach { assertNull(parseSchoolGrade(it)) }
    }

    @Test fun gradeValidationRunsBeforeBinaryRoundingChangesBoundaryValues() {
        assertNull(parseSchoolGrade("0.99999999999999999"))
        assertNull(parseSchoolGrade("6,0000000000000001"))
        assertEquals(6.0, parseSchoolGrade("6,0000000000000000")!!, 0.0)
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

    @Test fun averageThresholdUsesTheWrittenDecimalsRatherThanTheRoundedAverage() {
        fun reachesFour(vararg values: Pair<String, String>) =
            weightedGradeMeetsThreshold(values.map { it.first.toBigDecimal() to it.second.toBigDecimal() }, 4.toBigDecimal())

        assertTrue(reachesFour("1" to "1", "4.1" to "30"))
        assertFalse(reachesFour("3.999" to "1"))
        assertFalse(reachesFour("3.9999999999999999" to "1"))
        assertFalse(reachesFour("4" to "1e308", "3" to "1e-308"))
        assertTrue(reachesFour("4" to "1e308", "5" to "1e-308"))
        assertFalse(reachesFour())
    }

    @Test fun sortingKeepsDistinctUnicodeCategories() {
        val categories = gradeCategoryAverages(listOf(
            Triple(3.0, 1.0, "I"),
            Triple(5.0, 1.0, "İ"),
            Triple(4.0, 1.0, "ı")
        ))
        assertEquals(listOf("I", "İ", "ı"), categories.keys.toList())
        assertEquals(3.0, categories.getValue("I"), 0.000001)
        assertEquals(5.0, categories.getValue("İ"), 0.000001)
        assertEquals(4.0, categories.getValue("ı"), 0.000001)
    }

    @Test fun equivalentCategoryLabelsShareOneWeightedAverage() {
        val grades = listOf(
            Triple(2.0, 1.0, "Prüfungen"),
            Triple(6.0, 3.0, " PRU\u0308FUNGEN "),
            Triple(3.0, 1.0, "\u202f"),
            Triple(5.0, 1.0, "allgemein"),
            Triple(4.0, 1.0, "Mündliche  Tests"),
            Triple(6.0, 1.0, "mündliche\u00a0tests"),
        )

        val results = gradeCategoryAverages(grades)
        assertEquals(setOf("Allgemein", "Mündliche Tests", "Prüfungen"), results.keys)
        assertEquals(4.0, results.getValue("Allgemein"), 1e-12)
        assertEquals(5.0, results.getValue("Mündliche Tests"), 1e-12)
        assertEquals(5.0, results.getValue("Prüfungen"), 1e-12)
    }

    @Test fun nextGradeNeverRoundsTheMinimumDown() {
        // An exact 4.004 minimum would have been displayed as 4.00.
        val result = minimumNextGrade(listOf(4.496 to 1.0), 4.25, 1.0)
        assertEquals("4.01", formatMinimum(result))
    }

    @Test fun exactGradeAndLargeWeightsAreHandledAsDecimals() {
        assertEquals("6.00", formatMinimum(minimumNextGrade(listOf(2.0 to 0.3), 4.0, 0.3)))
        assertEquals("4.00", formatMinimum(minimumNextGrade(listOf(4.0 to 1e308), 4.0, 1e-308)))
    }

    @Test fun targetPointsOnlyRoundUpAndNeverExceedMaximum() {
        assertEquals("66.67", formatMinimum(minimumPointsForGrade(4.3332, 1.0, 6.0, 100.0)))
        assertEquals("37.50", formatMinimum(minimumPointsForGrade(4.0, 1.0, 5.0, 50.0)))
        assertEquals("12.345", formatMinimum(minimumPointsForGrade(6.0, 1.0, 6.0, 12.345)))
    }
}
