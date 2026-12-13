package com.andrin.examcountdown.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.graphics.vector.ImageVector

enum class HomeTab(
    val title: String,
    val shortTitle: String,
    val route: String,
    val icon: ImageVector
) {
    EXAMS("Prüfungen", "Prüfungen", "exams", Icons.Outlined.School),
    TIMETABLE("Stundenplan", "Plan", "timetable", Icons.Outlined.Schedule),
    EVENTS("Agenda", "Agenda", "events", Icons.Outlined.CalendarToday),
    GRADES("Notenrechner", "Noten", "grades", Icons.Outlined.Calculate),
    SETTINGS("Einstellungen", "Optionen", "settings", Icons.Outlined.Settings);

    companion object {
        fun fromRoute(route: String?): HomeTab = entries.firstOrNull { it.route == route } ?: EXAMS
    }
}
