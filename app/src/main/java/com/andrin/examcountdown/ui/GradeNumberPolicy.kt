package com.andrin.examcountdown.ui

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.util.Locale

private const val SWISS_GROUP_SEPARATORS = " '’\u00A0\u202F"
private val groupSeparator = Regex("[$SWISS_GROUP_SEPARATORS]")
private val groupedGradeNumber = Regex(
    """[+-]?[0-9]{1,3}(?:[$SWISS_GROUP_SEPARATORS][0-9]{3})+(?:[.,][0-9]+)?"""
)

private val decimalGradeNumber = Regex("""[+-]?(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)""")
private val categorySpaces = Regex("""[\s\p{Zs}]+""")

/** Accept decimal commas and dots without treating them as thousands separators. */
private fun normalizedGradeNumber(raw: String): String? {
    val input = raw.trim()
    val decimal = if (groupSeparator.containsMatchIn(input)) {
        if (!groupedGradeNumber.matches(input)) return null
        input.replace(groupSeparator, "")
    } else {
        input
    }
    if (!decimalGradeNumber.matches(decimal)) return null
    return decimal.replace(',', '.')
}

internal fun parseGradeNumber(raw: String): Double? =
    normalizedGradeNumber(raw)?.toDoubleOrNull()?.takeIf { it.isFinite() }

internal fun parseSchoolGradeDecimal(raw: String): BigDecimal? =
    normalizedGradeNumber(raw)?.toBigDecimalOrNull()?.takeIf { it in BigDecimal.ONE..6.toBigDecimal() }

internal fun parseSchoolGrade(raw: String): Double? = parseSchoolGradeDecimal(raw)?.toDouble()

internal fun parseGradeWeightDecimal(raw: String): BigDecimal? =
    normalizedGradeNumber(raw)?.toBigDecimalOrNull()?.takeIf {
        // The displayed average also needs a positive, finite binary weight.
        val weight = it.toDouble()
        weight.isFinite() && weight > 0.0
    }

internal fun parsePositiveGradeNumber(raw: String): Double? = parseGradeWeightDecimal(raw)?.toDouble()

/** Scale weights first so even large, finite weights cannot overflow the average. */
internal fun weightedGradeAverage(values: List<Pair<Double, Double>>): Double? {
    if (values.isEmpty()) return null
    val scale = values.maxOf { it.second }
    val weight = values.sumOf { it.second / scale }
    return values.sumOf { it.first * (it.second / scale) } / weight
}

/** Compare the written decimal grades and weights without rounding or dividing. */
internal fun weightedGradeMeetsThreshold(
    values: List<Pair<BigDecimal, BigDecimal>>,
    threshold: BigDecimal
): Boolean = values.isNotEmpty() && values.fold(BigDecimal.ZERO) { total, (grade, weight) ->
    total.add(grade.subtract(threshold).multiply(weight))
}.signum() >= 0

private fun normalizedGradeCategory(raw: String): String =
    Normalizer.normalize(raw, Normalizer.Form.NFC).replace(categorySpaces, " ").trim().ifBlank { "Allgemein" }

internal fun gradeCategoryAverages(grades: List<Triple<Double, Double, String>>): Map<String, Double> =
    grades.groupBy { normalizedGradeCategory(it.third).lowercase(Locale.ROOT) }
        .toSortedMap()
        .values.associate { group ->
            val label = normalizedGradeCategory(group.first().third)
            label to checkNotNull(weightedGradeAverage(group.map { it.first to it.second }))
        }

// A displayed minimum must never round down. Decimal arithmetic also keeps
// exact thresholds (for example 6.00 or 37.50) from jumping to the next cent.
internal fun minimumNextGrade(
    grades: List<Pair<Double, Double>>,
    targetAverage: Double,
    nextWeight: Double
): BigDecimal {
    val target = BigDecimal.valueOf(targetAverage)
    val weight = BigDecimal.valueOf(nextWeight)
    val amount = grades.fold(target.multiply(weight)) { sum, (grade, existingWeight) ->
        sum.add(target.subtract(BigDecimal.valueOf(grade)).multiply(BigDecimal.valueOf(existingWeight)))
    }
    return amount.divide(weight, 2, RoundingMode.CEILING)
}

internal fun minimumPointsForGrade(
    targetGrade: Double,
    minGrade: Double,
    maxGrade: Double,
    maxPoints: Double
): BigDecimal {
    val lower = BigDecimal.valueOf(minGrade)
    val upper = BigDecimal.valueOf(maxGrade)
    val cap = BigDecimal.valueOf(maxPoints)
    return BigDecimal.valueOf(targetGrade).subtract(lower)
        .multiply(cap)
        .divide(upper.subtract(lower), 2, RoundingMode.CEILING)
        .min(cap)
}

internal fun formatMinimum(value: BigDecimal): String =
    value.setScale(maxOf(2, value.stripTrailingZeros().scale())).toPlainString().replace('.', ',')
