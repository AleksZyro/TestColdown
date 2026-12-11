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

internal data class GradeScale(val minimum: BigDecimal, val maximum: BigDecimal, val passing: BigDecimal) {
    companion object {
        val Default = GradeScale(BigDecimal.ONE, 6.toBigDecimal(), 4.toBigDecimal())
    }
}

internal fun parseGradeScale(minimum: String, maximum: String, passing: String): GradeScale? {
    val lower = normalizedGradeNumber(minimum)?.toBigDecimalOrNull() ?: return null
    val upper = normalizedGradeNumber(maximum)?.toBigDecimalOrNull() ?: return null
    val threshold = normalizedGradeNumber(passing)?.toBigDecimalOrNull() ?: return null
    if (!lower.toDouble().isFinite() || !upper.toDouble().isFinite() ||
        lower >= upper || !(upper.toDouble() - lower.toDouble()).isFinite() || threshold !in lower..upper
    ) return null
    return GradeScale(lower, upper, threshold)
}

internal fun parseSchoolGradeDecimal(raw: String, scale: GradeScale = GradeScale.Default): BigDecimal? =
    normalizedGradeNumber(raw)?.toBigDecimalOrNull()?.takeIf { it in scale.minimum..scale.maximum }

internal fun parseSchoolGrade(raw: String, scale: GradeScale = GradeScale.Default): Double? =
    parseSchoolGradeDecimal(raw, scale)?.toDouble()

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
    val average = values.sumOf { it.first * ((it.second / scale) / weight) }
    return average.coerceIn(values.minOf { it.first }, values.maxOf { it.first })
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
): BigDecimal = minimumNextGrade(
    grades.map { (grade, weight) -> grade.toBigDecimal() to weight.toBigDecimal() },
    targetAverage.toBigDecimal(),
    nextWeight.toBigDecimal()
)

internal fun minimumNextGrade(
    grades: List<Pair<BigDecimal, BigDecimal>>,
    target: BigDecimal,
    weight: BigDecimal,
    decimalPlaces: Int = 2
): BigDecimal {
    val amount = grades.fold(target.multiply(weight)) { sum, (grade, existingWeight) ->
        sum.add(target.subtract(grade).multiply(existingWeight))
    }
    return amount.divide(weight, decimalPlaces, RoundingMode.CEILING)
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
    value.setScale(maxOf(2, value.stripTrailingZeros().scale())).toPlainString()
