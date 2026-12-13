package com.andrin.examcountdown.ui

import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
internal data class GradeRow(
    val id: Int,
    val grade: String,
    val weight: String,
    val category: String
)

internal class GradeRowStorage(private val preferences: SharedPreferences) {
    fun load(): List<GradeRow>? = runCatching {
        preferences.getString(ROWS_KEY, null)?.let { Json.decodeFromString<List<GradeRow>>(it) }
    }.getOrNull()?.takeIf { it.isNotEmpty() }

    fun save(rows: List<GradeRow>) {
        preferences.edit().putString(ROWS_KEY, Json.encodeToString(rows)).apply()
    }

    private companion object {
        const val ROWS_KEY = "rows"
    }
}

internal fun nextGradeRowId(rows: List<GradeRow>): Int {
    val inUse = rows.mapTo(HashSet()) { it.id }
    var candidate = (rows.maxOfOrNull { it.id } ?: 0) + 1
    while (candidate in inUse) candidate++
    return candidate
}
