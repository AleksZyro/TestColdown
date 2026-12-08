package com.andrin.examcountdown.ui.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import com.andrin.examcountdown.ui.AppFilterChip as FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.andrin.examcountdown.ui.StudyWorldHeader
import com.andrin.examcountdown.ui.StudyScene
import com.andrin.examcountdown.ui.AppTextField
import com.andrin.examcountdown.ui.ActiveFilterChip
import com.andrin.examcountdown.ui.FilterControls
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Close
import com.andrin.examcountdown.model.TimetableChangeEntry
import com.andrin.examcountdown.model.TimetableChangeType
import com.andrin.examcountdown.model.TimetableLesson
import com.andrin.examcountdown.ui.tabs.events.TimetableTabEvent
import com.andrin.examcountdown.ui.tabs.state.TimetableTabUiState
import com.andrin.examcountdown.util.SchoolTime
import com.andrin.examcountdown.util.formatCompactDay
import com.andrin.examcountdown.util.formatDayHeader
import com.andrin.examcountdown.util.formatExamDateShort
import com.andrin.examcountdown.util.formatTimeRange
import java.time.Instant
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

internal enum class TimetableViewMode(val title: String) {
    LIST("Liste"),
    WEEK("Woche")
}

internal enum class TimetableFilter(val title: String) {
    ALL("Alle"),
    ONLY_TODAY("Heute"),
    ONLY_MOVED("Verschoben"),
    ONLY_ROOM_CHANGED("Raumwechsel")
}

internal data class TimetableLessonInterval(
    val startsAtEpochMillis: Long,
    val endsAtEpochMillis: Long
) {
    fun isActiveAt(nowMillis: Long): Boolean = nowMillis in startsAtEpochMillis until endsAtEpochMillis
}

internal data class TimetableLiveLesson(
    val title: String,
    val location: String?,
    val interval: TimetableLessonInterval
)

internal data class TimetableLessonBlock(
    val id: String,
    val title: String,
    val location: String?,
    val originalLocation: String?,
    val startsAtEpochMillis: Long,
    val endsAtEpochMillis: Long,
    val isMoved: Boolean,
    val isLocationChanged: Boolean,
    val isCancelledSlot: Boolean,
    val lessonCount: Int,
    val intervals: List<TimetableLessonInterval> = listOf(TimetableLessonInterval(startsAtEpochMillis, endsAtEpochMillis))
)
@Composable
@OptIn(ExperimentalLayoutApi::class)
fun TimetableTabContent(
    state: TimetableTabUiState,
    onEvent: (TimetableTabEvent) -> Unit
) {
    val lessons = state.lessons
    val changes = state.changes
    val hasIcalUrl = state.hasIcalUrl
    val onOpenIcalImport = { onEvent(TimetableTabEvent.OpenIcalImport) }
    val onClearChanges = { onEvent(TimetableTabEvent.ClearChanges) }

    if (lessons.isEmpty()) {
        if (changes.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item("today-changes-feed-empty") {
                    TimetableChangesCard(
                        changes = changes.take(6),
                        onClear = onClearChanges
                    )
                }
                item("timetable-empty-state") {
                    TimetableEmptyState(
                        hasIcalUrl = hasIcalUrl,
                        onOpenIcalImport = onOpenIcalImport,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        } else {
            TimetableEmptyState(
                hasIcalUrl = hasIcalUrl,
                onOpenIcalImport = onOpenIcalImport,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    var query by rememberSaveable { mutableStateOf("") }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var selectedFilter by rememberSaveable { mutableStateOf(TimetableFilter.ALL) }
    var viewMode by rememberSaveable { mutableStateOf(TimetableViewMode.LIST) }
    var weekOffset by rememberSaveable { mutableIntStateOf(0) }

    val lessonsWithCancelledSlots = remember(lessons) { addCancelledSlotEntries(lessons) }
    val mergedLessons = remember(lessonsWithCancelledSlots) {
        mergeConsecutiveLessons(lessonsWithCancelledSlots)
    }
    val schoolZone = SchoolTime.schoolZone
    val boundaries = remember(mergedLessons) {
        mergedLessons.asSequence()
            .filterNot { it.isCancelledSlot }
            .flatMap { it.intervals.asSequence() }
            .flatMap { sequenceOf(it.startsAtEpochMillis, it.endsAtEpochMillis) }
            .distinct().sorted().toList()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val nowMillis by produceState(SchoolTime.nowMillis(), boundaries, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                val current = SchoolTime.nowMillis()
                value = current
                val nextMidnight = Instant.ofEpochMilli(current).atZone(schoolZone)
                    .toLocalDate().plusDays(1).atStartOfDay(schoolZone).toInstant().toEpochMilli()
                val nextLessonBoundary = boundaries.firstOrNull { it > current } ?: nextMidnight
                // Refresh at transitions, but also re-read the wall clock periodically.
                delay((minOf(nextLessonBoundary, nextMidnight) - current).coerceIn(1L, 60_000L))
            }
        }
    }
    val today = remember(nowMillis) { Instant.ofEpochMilli(nowMillis).atZone(schoolZone).toLocalDate() }
    val filteredLessons = remember(mergedLessons, selectedFilter, query, today) {
        filterTimetableBlocks(
            lessons = mergedLessons,
            filter = selectedFilter,
            schoolZone = schoolZone,
            query = query,
            today = today
        )
    }
    val grouped = remember(filteredLessons) {
        filteredLessons
            .groupBy { lesson ->
                Instant.ofEpochMilli(lesson.startsAtEpochMillis)
                    .atZone(schoolZone)
                    .toLocalDate()
            }
            .toSortedMap()
    }
    val todayChanges = remember(changes, today) {
        changes.filter { entry ->
            Instant.ofEpochMilli(entry.changedAtEpochMillis)
                .atZone(schoolZone)
                .toLocalDate() == today &&
                entry.changeType != TimetableChangeType.ADDED
        }
    }
    // A compact card can contain a break. The live overview uses individual lessons.
    val visibleLiveLessons = remember(filteredLessons) {
        filteredLessons.asSequence()
            .filterNot { it.isCancelledSlot }
            .flatMap { block ->
                block.intervals.asSequence().map { TimetableLiveLesson(block.title, block.location, it) }
            }
            .distinct()
            .sortedBy { it.interval.startsAtEpochMillis }
            .toList()
    }
    val activeLessons = remember(visibleLiveLessons, nowMillis) {
        visibleLiveLessons.filter { it.interval.isActiveAt(nowMillis) }
    }
    val upcomingLessons = remember(visibleLiveLessons, nowMillis) {
        val future = visibleLiveLessons.asSequence().dropWhile { it.interval.startsAtEpochMillis <= nowMillis }
        val nextStart = future.firstOrNull()?.interval?.startsAtEpochMillis
        future.takeWhile { it.interval.startsAtEpochMillis == nextStart }.toList()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item("study-timetable-heading") {
            StudyWorldHeader("Dein Schultag", "Zeiten, Räume & Änderungen", illustrated = false, scene = StudyScene.TIMETABLE)
        }
        item(key = "timetable-controls") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppTextField(
                        value = query, onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("Stundenplan durchsuchen") }, placeholder = { Text("Fach oder Raum") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Search
                        ),
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        trailingIcon = {
                            if (query.isNotBlank()) IconButton(onClick = { query = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Stundenplansuche löschen")
                            }
                        }
                    )
                    FilterControls(
                        resultLabel = "${filteredLessons.size} ${if (filteredLessons.size == 1) "Eintrag" else "Einträge"}",
                        activeCount = listOf(query.isNotBlank(), selectedFilter != TimetableFilter.ALL).count { it },
                        expanded = showFilters,
                        onToggle = { showFilters = !showFilters },
                        onReset = { query = ""; selectedFilter = TimetableFilter.ALL }
                    )
                    if (query.isNotBlank() || selectedFilter != TimetableFilter.ALL) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (query.isNotBlank()) ActiveFilterChip("Suche: ${query.trim()}") { query = "" }
                            if (selectedFilter != TimetableFilter.ALL) ActiveFilterChip(selectedFilter.title) {
                                selectedFilter = TimetableFilter.ALL
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TimetableViewMode.entries.forEach { mode ->
                            TimetableChoiceChip(
                                text = mode.title,
                                selected = viewMode == mode,
                                onClick = { viewMode = mode }
                            )
                        }
                    }

                    if (showFilters) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TimetableFilter.entries.forEach { filter ->
                                TimetableChoiceChip(
                                    text = filter.title,
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (todayChanges.isNotEmpty()) {
            item(key = "today-changes-feed") {
                TimetableChangesCard(
                    changes = todayChanges,
                    onClear = onClearChanges
                )
            }
        }

        // List cards already show the current lesson; reserve the overview for the week grid.
        if (viewMode == TimetableViewMode.WEEK) {
            item(key = "now-next-lesson") {
                TimetableNowNextCard(
                    activeLessons = activeLessons,
                    upcomingLessons = upcomingLessons
                )
            }
        }

        if (viewMode == TimetableViewMode.WEEK) {
            item(key = "week-grid") {
                TimetableWeekGrid(
                    groupedLessons = grouped,
                    today = today,
                    weekOffset = weekOffset,
                    onWeekOffsetChange = { weekOffset = it }
                )
            }
        } else if (grouped.isEmpty()) {
            item(key = "no-filter-results") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Text(
                        text = "Keine Lektionen für den gewählten Filter.",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            grouped.forEach { (date, dayLessons) ->
                item(key = "header-$date") {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = formatDayHeader(dayLessons.first().startsAtEpochMillis),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                items(items = dayLessons, key = { it.id }) { lesson ->
                    TimetableLessonCard(
                        lesson = lesson,
                        isCurrent = !lesson.isCancelledSlot &&
                            lesson.intervals.any { it.isActiveAt(nowMillis) }
                    )
                }
            }
        }
    }
}
