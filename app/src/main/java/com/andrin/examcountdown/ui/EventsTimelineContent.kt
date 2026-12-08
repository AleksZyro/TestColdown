package com.andrin.examcountdown.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.model.SchoolEvent
import com.andrin.examcountdown.model.SchoolEventType
import com.andrin.examcountdown.model.TimetableLesson
import com.andrin.examcountdown.ui.theme.AppDimens
import com.andrin.examcountdown.util.SchoolTime
import com.andrin.examcountdown.util.schoolPickerTime
import com.andrin.examcountdown.util.agendaStartAtTime
import com.andrin.examcountdown.util.agendaStartOnDate
import com.andrin.examcountdown.util.formatCountdown
import com.andrin.examcountdown.util.formatExamDateShort
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class CalendarSourceFilter(val title: String) {
    ALL("Alle"),
    EXAMS_ONLY("Prüfungen"),
    LESSONS_ONLY("Unterricht"),
    EVENTS_ONLY("Termine")
}

private enum class AgendaLayoutMode(val title: String) {
    LIST("Liste"),
    MONTH("Kalender"),
    DAY("Tag")
}

private enum class CalendarItemKind {
    EXAM,
    LESSON,
    EVENT
}

private data class CalendarTimelineItem(
    val id: String,
    val kind: CalendarItemKind,
    val title: String,
    val subtitle: String,
    val startsAtEpochMillis: Long,
    val endsAtEpochMillis: Long?,
    val location: String?,
    val isAllDay: Boolean,
    val eventType: SchoolEventType? = null,
    val canDelete: Boolean = false
)

private data class DayKindSummary(
    val hasExam: Boolean,
    val hasLesson: Boolean,
    val hasEvent: Boolean
)

private const val AGENDA_MONTH_DAY_CELL_ASPECT_RATIO = 0.80f

internal fun hasActiveAgendaFilters(
    searchQuery: String,
    sourceFilterIsAll: Boolean
): Boolean {
    return searchQuery.isNotBlank() || !sourceFilterIsAll
}

internal fun shouldShowEnableEventImportAction(
    sourceFilterIsEventsOnly: Boolean,
    importEventsEnabled: Boolean
): Boolean {
    return sourceFilterIsEventsOnly && !importEventsEnabled
}

@Composable
private fun EventControlsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.Medium
    )
}

@Composable
private fun EventChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    )
}

@Composable
fun EventsTimelineContent(
    exams: List<Exam>,
    lessons: List<TimetableLesson>,
    events: List<SchoolEvent>,
    hasIcalUrl: Boolean,
    importEventsEnabled: Boolean,
    onOpenIcalImport: () -> Unit,
    onEnableEventsImportAndSync: () -> Unit,
    onAddCustomEvents: (List<SchoolEvent>) -> Unit,
    onDeleteCustomEvent: (String) -> Unit,
    onUpdateCustomEvent: (SchoolEvent) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sourceFilter by rememberSaveable { mutableStateOf(CalendarSourceFilter.ALL) }
    var layoutMode by rememberSaveable { mutableStateOf(AgendaLayoutMode.MONTH) }
    var showAdvancedFilters by rememberSaveable { mutableStateOf(false) }
    var showAddCustomEventDialog by rememberSaveable { mutableStateOf(false) }
    var eventDialogInitialStartsAtMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingEventId by rememberSaveable { mutableStateOf<String?>(null) }
    val schoolZone = SchoolTime.schoolZone
    var dayFocusEpochDay by rememberSaveable {
        mutableStateOf(Instant.ofEpochMilli(SchoolTime.nowMillis()).atZone(schoolZone).toLocalDate().toEpochDay())
    }
    val editingEvent = remember(editingEventId, events) {
        editingEventId?.let { id -> events.firstOrNull { it.id == id } }
    }
    val selectedDayForTimeline = remember(dayFocusEpochDay) {
        LocalDate.ofEpochDay(dayFocusEpochDay)
    }

    BackHandler(enabled = layoutMode == AgendaLayoutMode.DAY) {
        layoutMode = AgendaLayoutMode.MONTH
    }

    val items = remember(exams, lessons, events) {
        buildList {
            exams.forEach { exam ->
                add(
                    CalendarTimelineItem(
                        id = "exam-${exam.id}",
                        kind = CalendarItemKind.EXAM,
                        title = exam.title,
                        subtitle = exam.subject?.takeIf { it.isNotBlank() }?.let { "Fach: $it" } ?: "Prüfung",
                        startsAtEpochMillis = exam.startsAtEpochMillis,
                        endsAtEpochMillis = null,
                        location = exam.location,
                        isAllDay = false
                    )
                )
            }
            lessons.forEach { lesson ->
                add(
                    CalendarTimelineItem(
                        id = "lesson-${lesson.id}",
                        kind = CalendarItemKind.LESSON,
                        title = lesson.title,
                        subtitle = if (lesson.isMoved) "Verschoben" else "Lektion",
                        startsAtEpochMillis = lesson.startsAtEpochMillis,
                        endsAtEpochMillis = lesson.endsAtEpochMillis,
                        location = lesson.location,
                        isAllDay = false
                    )
                )
            }
            events.forEach { event ->
                val isManualEvent = event.source.equals("manual", ignoreCase = true) ||
                    event.id.startsWith("manual-event:")
                add(
                    CalendarTimelineItem(
                        id = "event-${event.id}",
                        kind = CalendarItemKind.EVENT,
                        title = event.title,
                        subtitle = if (isManualEvent) "Eigener Termin" else eventTypeLabel(event.type),
                        startsAtEpochMillis = event.startsAtEpochMillis,
                        endsAtEpochMillis = event.endsAtEpochMillis,
                        location = event.location,
                        isAllDay = event.isAllDay,
                        eventType = event.type,
                        canDelete = isManualEvent
                    )
                )
            }
        }.sortedBy { it.startsAtEpochMillis }
    }

    val expirationTimes = remember(items) {
        items.mapNotNull { item ->
            val end = item.endsAtEpochMillis ?: item.startsAtEpochMillis
            when {
                end > item.startsAtEpochMillis -> end
                end < Long.MAX_VALUE -> end + 1
                else -> null
            }
        }.sorted()
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val now by produceState(SchoolTime.nowMillis(), expirationTimes, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                val current = SchoolTime.nowMillis()
                value = current
                val nextMidnight = Instant.ofEpochMilli(current).atZone(schoolZone).toLocalDate()
                    .plusDays(1).atStartOfDay(schoolZone).toInstant().toEpochMilli()
                val nextExpiration = expirationTimes.firstOrNull { it > current } ?: nextMidnight
                // Re-read the wall clock after resumes or a system time adjustment.
                delay((minOf(nextMidnight, nextExpiration) - current).coerceIn(1L, 60_000L))
            }
        }
    }
    val today = remember(now) { Instant.ofEpochMilli(now).atZone(schoolZone).toLocalDate() }

    val filteredItems = remember(items, sourceFilter, searchQuery, now) {
        val query = searchQuery.trim().lowercase(Locale.ROOT)

        items.filter { item ->
            val matchesSource = when (sourceFilter) {
                CalendarSourceFilter.ALL -> true
                CalendarSourceFilter.EXAMS_ONLY -> item.kind == CalendarItemKind.EXAM
                CalendarSourceFilter.LESSONS_ONLY -> item.kind == CalendarItemKind.LESSON
                CalendarSourceFilter.EVENTS_ONLY -> item.kind == CalendarItemKind.EVENT
            }
            val itemEnd = item.endsAtEpochMillis ?: item.startsAtEpochMillis
            val matchesWindow = itemEnd > now ||
                (itemEnd == now && itemEnd <= item.startsAtEpochMillis)
            val matchesQuery = query.isBlank() || listOf(
                item.title,
                item.subtitle,
                item.location.orEmpty()
            ).joinToString(" ").lowercase(Locale.ROOT).contains(query)

            matchesSource && matchesWindow && matchesQuery
        }
    }

    if (showAddCustomEventDialog) {
        AddCustomEventDialog(
            initialStartsAtMillis = eventDialogInitialStartsAtMillis,
            editingEvent = editingEvent,
            onDismiss = {
                showAddCustomEventDialog = false
                eventDialogInitialStartsAtMillis = null
                editingEventId = null
            },
            onSave = { createdEvent ->
                showAddCustomEventDialog = false
                eventDialogInitialStartsAtMillis = null
                editingEventId = null
                if (editingEvent != null) {
                    onUpdateCustomEvent(createdEvent)
                } else {
                    onAddCustomEvents(listOf(createdEvent))
                }
            }
        )
    }

    if (items.isEmpty()) {
        EventEmptyState(
            hasIcalUrl = hasIcalUrl,
            importEventsEnabled = importEventsEnabled,
            onOpenIcalImport = onOpenIcalImport,
            onEnableEventsImportAndSync = onEnableEventsImportAndSync,
            onAddEvent = {
                eventDialogInitialStartsAtMillis = null
                editingEventId = null
                showAddCustomEventDialog = true
            }
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = AppDimens.screenHorizontalPadding,
            vertical = AppDimens.sectionSpacing
        ),
        verticalArrangement = Arrangement.spacedBy(AppDimens.itemSpacing)
    ) {
        item("study-agenda-heading") {
            StudyWorldHeader("Deine Woche", "Prüfungen, Unterricht & Termine", illustrated = false, scene = StudyScene.AGENDA)
        }
        item("calendar-controls") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                ),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(AppDimens.cardInnerPadding),
                    verticalArrangement = Arrangement.spacedBy(AppDimens.itemSpacing)
                ) {
                    AppTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Suche") },
                        placeholder = { Text("Titel, Fach oder Ort") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            imeAction = androidx.compose.ui.text.input.ImeAction.Search
                        ),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Suche zurücksetzen"
                                    )
                                }
                            }
                        }
                    )

                    val activeCount = (if (searchQuery.isNotBlank()) 1 else 0) +
                        (if (sourceFilter != CalendarSourceFilter.ALL) 1 else 0)
                    FilterControls(
                        resultLabel = "${filteredItems.size} " + if (filteredItems.size == 1) "Eintrag" else "Einträge",
                        activeCount = activeCount,
                        expanded = showAdvancedFilters,
                        onToggle = { showAdvancedFilters = !showAdvancedFilters },
                        onReset = { searchQuery = ""; sourceFilter = CalendarSourceFilter.ALL }
                    )
                    if (hasActiveAgendaFilters(searchQuery, sourceFilter == CalendarSourceFilter.ALL)) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (searchQuery.isNotBlank()) ActiveFilterChip(searchQuery.trim()) { searchQuery = "" }
                            if (sourceFilter != CalendarSourceFilter.ALL) ActiveFilterChip(sourceFilter.title) {
                                sourceFilter = CalendarSourceFilter.ALL
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AgendaLayoutMode.entries.forEach { mode ->
                            EventChoiceChip(
                                text = mode.title,
                                selected = layoutMode == mode,
                                onClick = { layoutMode = mode }
                            )
                        }
                    }

                    if (showAdvancedFilters) {
                        EventControlsSectionLabel("Inhalt")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CalendarSourceFilter.entries.forEach { filter ->
                                EventChoiceChip(
                                    text = filter.title,
                                    selected = sourceFilter == filter,
                                    onClick = { sourceFilter = filter }
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            showAddCustomEventDialog = true
                            editingEventId = null
                            eventDialogInitialStartsAtMillis = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("Neuer Termin")
                    }

                    if (shouldShowEnableEventImportAction(
                            sourceFilterIsEventsOnly = sourceFilter == CalendarSourceFilter.EVENTS_ONLY,
                            importEventsEnabled = importEventsEnabled
                        )) {
                        OutlinedButton(onClick = onEnableEventsImportAndSync, modifier = Modifier.fillMaxWidth()) {
                            Text("Event-Import aktivieren")
                        }
                    }
                }
            }
        }

        if (filteredItems.isEmpty()) {
            item("calendar-empty-filtered") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                    ),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (sourceFilter == CalendarSourceFilter.EVENTS_ONLY && !importEventsEnabled) {
                                "Event-Import ist deaktiviert."
                            } else {
                                "Keine Einträge für den aktuellen Filter."
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        OutlinedButton(onClick = {
                            searchQuery = ""
                            sourceFilter = CalendarSourceFilter.ALL
                        }) {
                            Text("Filter zurücksetzen")
                        }
                    }
                }
            }
        } else if (layoutMode == AgendaLayoutMode.MONTH) {
            item("month-grid") {
                AgendaMonthContent(
                    items = filteredItems,
                    schoolZone = schoolZone,
                    today = today,
                    onOpenDay = { day ->
                        dayFocusEpochDay = day.toEpochDay()
                        layoutMode = AgendaLayoutMode.DAY
                    }
                )
            }
        } else if (layoutMode == AgendaLayoutMode.DAY) {
            item("day-timeline") {
                AgendaDayTimelineContent(
                    date = selectedDayForTimeline,
                    items = filteredItems,
                    schoolZone = schoolZone,
                    today = today,
                    onPreviousDay = { dayFocusEpochDay -= 1L },
                    onNextDay = { dayFocusEpochDay += 1L },
                    onJumpToToday = {
                        dayFocusEpochDay = schoolPickerTime(SchoolTime.nowMillis()).toLocalDate().toEpochDay()
                    },
                    onAddEvent = {
                        val startAt = selectedDayForTimeline
                            .atTime(17, 0)
                            .atZone(schoolZone)
                            .toInstant()
                            .toEpochMilli()
                        eventDialogInitialStartsAtMillis = startAt
                        editingEventId = null
                        showAddCustomEventDialog = true
                    },
                    onEditEvent = { eventId ->
                        editingEventId = eventId
                        eventDialogInitialStartsAtMillis = null
                        showAddCustomEventDialog = true
                    },
                    onDeleteEvent = onDeleteCustomEvent
                )
            }
        } else {
            items(items = filteredItems, key = { it.id }) { item ->
                CalendarTimelineCard(
                    item = item,
                    schoolZone = schoolZone,
                    onDeleteCustomEvent = onDeleteCustomEvent
                )
            }
        }
    }
}

@Composable
private fun AgendaMonthContent(
    items: List<CalendarTimelineItem>,
    schoolZone: ZoneId,
    today: LocalDate,
    onOpenDay: (LocalDate) -> Unit
) {
    var monthAnchorEpochDay by rememberSaveable { mutableStateOf(today.withDayOfMonth(1).toEpochDay()) }
    var selectedEpochDay by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    val month = remember(monthAnchorEpochDay) { YearMonth.from(LocalDate.ofEpochDay(monthAnchorEpochDay)) }
    val selectedDate = remember(selectedEpochDay) { LocalDate.ofEpochDay(selectedEpochDay) }

    LaunchedEffect(monthAnchorEpochDay) {
        if (YearMonth.from(selectedDate) != month) {
            selectedEpochDay = month.atDay(1).toEpochDay()
        }
    }

    val itemsByDate = remember(items, schoolZone, month) {
        val firstVisibleDay = month.atDay(1)
        val lastVisibleDay = month.atEndOfMonth()
        buildMap<LocalDate, MutableList<CalendarTimelineItem>> {
            items.forEach { item ->
                val dates = agendaLocalDays(item.startsAtEpochMillis, item.endsAtEpochMillis, item.isAllDay, schoolZone)
                var day = maxOf(dates.start, firstVisibleDay)
                val lastDay = minOf(dates.endInclusive, lastVisibleDay)
                while (day <= lastDay) {
                    getOrPut(day) { mutableListOf() }.add(item)
                    if (day == lastDay) break
                    day = day.plusDays(1)
                }
            }
        }
    }
    val dayTimeBounds = remember(itemsByDate) {
        itemsByDate.mapValues { (_, dayItems) ->
            val timed = dayItems.filter { !it.isAllDay }
            if (timed.isEmpty()) {
                null
            } else {
                val startsAt = timed.minOf { it.startsAtEpochMillis }
                val endsAt = timed.maxOf { it.endsAtEpochMillis ?: it.startsAtEpochMillis }
                startsAt to endsAt
            }
        }
    }
    val dayKindSummary = remember(itemsByDate) {
        itemsByDate.mapValues { (_, dayItems) ->
            DayKindSummary(
                hasExam = dayItems.any { it.kind == CalendarItemKind.EXAM },
                hasLesson = dayItems.any { it.kind == CalendarItemKind.LESSON },
                hasEvent = dayItems.any { it.kind == CalendarItemKind.EVENT }
            )
        }
    }
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMMM yyyy", Locale.GERMAN) }
    val selectedDayFormatter = remember { DateTimeFormatter.ofPattern("EEE, dd.MM.", Locale.GERMAN) }
    val selectedCount = itemsByDate[selectedDate].orEmpty().size

    val firstDayOfMonth = month.atDay(1)
    val leadingEmpty = firstDayOfMonth.dayOfWeek.value - 1
    val totalCells = leadingEmpty + month.lengthOfMonth()
    val weekRows = (totalCells + 6) / 7
    val previousMonth = remember(month) { month.minusMonths(1) }
    val weekdayLabels = remember { listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So") }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
            ),
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier.padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = {
                        val previous = month.minusMonths(1).atDay(1)
                        monthAnchorEpochDay = previous.toEpochDay()
                        selectedEpochDay = previous.toEpochDay()
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Vorheriger Monat")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = month.format(monthFormatter),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$selectedCount Einträge am gewählten Tag",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = {
                        val next = month.plusMonths(1).atDay(1)
                        monthAnchorEpochDay = next.toEpochDay()
                        selectedEpochDay = next.toEpochDay()
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Nächster Monat")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = {
                            val currentDay = schoolPickerTime(SchoolTime.nowMillis()).toLocalDate()
                            monthAnchorEpochDay = currentDay.withDayOfMonth(1).toEpochDay()
                            selectedEpochDay = currentDay.toEpochDay()
                        }
                    ) {
                        Text("Heute")
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                    ) {
                        Text(
                            text = selectedDate.format(selectedDayFormatter),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        weekdayLabels.forEach { label ->
                            Text(
                                text = label,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                repeat(weekRows) { rowIndex ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        repeat(7) { weekdayIndex ->
                            val cellIndex = rowIndex * 7 + weekdayIndex
                            val dayNumber = cellIndex - leadingEmpty + 1
                            if (dayNumber in 1..month.lengthOfMonth()) {
                                val day = month.atDay(dayNumber)
                                val kindSummary = dayKindSummary[day] ?: DayKindSummary(
                                    hasExam = false,
                                    hasLesson = false,
                                    hasEvent = false
                                )
                                CalendarDayCell(
                                    modifier = Modifier.weight(1f),
                                    day = day,
                                    isSelected = day == selectedDate,
                                    isToday = day == today,
                                    itemCount = itemsByDate[day].orEmpty().size,
                                    hasExam = kindSummary.hasExam,
                                    hasLesson = kindSummary.hasLesson,
                                    hasEvent = kindSummary.hasEvent,
                                    onClick = {
                                        selectedEpochDay = day.toEpochDay()
                                        onOpenDay(day)
                                    }
                                )
                            } else {
                                val outsideDayNumber = if (dayNumber < 1) {
                                    previousMonth.lengthOfMonth() + dayNumber
                                } else {
                                    dayNumber - month.lengthOfMonth()
                                }
                                CalendarOutsideDayCell(
                                    modifier = Modifier.weight(1f),
                                    dayNumber = outsideDayNumber
                                )
                            }
                        }
                    }
                }
            }
        }

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        ) {
            val dayBounds = dayTimeBounds[selectedDate]
            val infoText = if (dayBounds != null) {
                val startText = Instant.ofEpochMilli(dayBounds.first)
                    .atZone(schoolZone)
                    .toLocalTime()
                    .format(DateTimeFormatter.ofPattern("HH:mm"))
                val endText = Instant.ofEpochMilli(dayBounds.second)
                    .atZone(schoolZone)
                    .toLocalTime()
                    .format(DateTimeFormatter.ofPattern("HH:mm"))
                "Tag tippen für Details ($startText-$endText)"
            } else {
                "Tag tippen für Details"
            }
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = infoText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    modifier: Modifier = Modifier,
    day: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    itemCount: Int,
    hasExam: Boolean,
    hasLesson: Boolean,
    hasEvent: Boolean,
    onClick: () -> Unit
) {
    val containerColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        isToday -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
    }
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier
            .aspectRatio(AGENDA_MONTH_DAY_CELL_ASPECT_RATIO)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        tonalElevation = if (isSelected || isToday) 2.dp else 0.dp,
        border = BorderStroke(1.dp, borderColor.copy(alpha = if (isSelected || isToday) 0.9f else 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = day.dayOfMonth.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isToday) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape
                                )
                        )
                    }
                }
            }
            if (itemCount > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (hasExam) {
                            DayKindDot(color = MaterialTheme.colorScheme.primary)
                        }
                        if (hasLesson) {
                            DayKindDot(color = MaterialTheme.colorScheme.tertiary)
                        }
                        if (hasEvent) {
                            DayKindDot(color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                    DayCountBadge(
                        itemCount = itemCount,
                        modifier = Modifier.padding(end = 1.dp, bottom = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DayCountBadge(
    itemCount: Int,
    modifier: Modifier = Modifier
) {
    val compactText = if (itemCount >= 9) "9+" else itemCount.toString()
    val minWidth = if (compactText.length > 1) 24.dp else 16.dp
    Surface(
        modifier = modifier.defaultMinSize(minWidth = minWidth, minHeight = 14.dp),
        shape = RoundedCornerShape(percent = 50),
        color = MaterialTheme.colorScheme.secondaryContainer
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = compactText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
private fun CalendarOutsideDayCell(
    modifier: Modifier = Modifier,
    dayNumber: Int
) {
    Surface(
        modifier = modifier.aspectRatio(AGENDA_MONTH_DAY_CELL_ASPECT_RATIO),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            contentAlignment = Alignment.TopStart
        ) {
            Text(
                text = dayNumber.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
private fun DayKindDot(color: Color) {
    Box(
        modifier = Modifier
            .size(4.dp)
            .background(color = color, shape = CircleShape)
    )
}

@Composable
private fun AgendaDayTimelineContent(
    date: LocalDate,
    items: List<CalendarTimelineItem>,
    schoolZone: ZoneId,
    today: LocalDate,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onJumpToToday: () -> Unit,
    onAddEvent: () -> Unit,
    onEditEvent: (String) -> Unit,
    onDeleteEvent: (String) -> Unit
) {
    val dayItems = remember(items, date, schoolZone) {
        items.filter { item ->
            date in agendaLocalDays(item.startsAtEpochMillis, item.endsAtEpochMillis, item.isAllDay, schoolZone)
        }.sortedBy { it.startsAtEpochMillis }
    }
    val timedItems = remember(dayItems) { dayItems.filter { !it.isAllDay } }
    val allDayItems = remember(dayItems) { dayItems.filter { it.isAllDay } }
    val nextMidnight = remember(date, schoolZone) {
        date.plusDays(1).atStartOfDay(schoolZone).toInstant().toEpochMilli()
    }
    // The day view contains timed items on their start date. Use only the
    // part of an overnight event that belongs to that date for the hour grid.
    // The item card continues to display the event's actual dates and times.
    val endWithinDay = remember(timedItems, nextMidnight) {
        timedItems.maxOfOrNull {
            (it.endsAtEpochMillis ?: it.startsAtEpochMillis).coerceAtLeast(it.startsAtEpochMillis)
        }?.coerceAtMost(nextMidnight)
    }
    val dayStartEndText = remember(timedItems, allDayItems, schoolZone, endWithinDay, nextMidnight) {
        if (endWithinDay != null) {
            val formatter = DateTimeFormatter.ofPattern("HH:mm")
            val startsAt = timedItems.minOf { it.startsAtEpochMillis }
            val startText = Instant.ofEpochMilli(startsAt).atZone(schoolZone).format(formatter)
            val endText = if (endWithinDay == nextMidnight) "24:00" else
                Instant.ofEpochMilli(endWithinDay).atZone(schoolZone).format(formatter)
            "Tag: $startText - $endText"
        } else if (allDayItems.isNotEmpty()) {
            "Tag: ganztägige Einträge"
        } else {
            "Keine Einträge"
        }
    }
    val hoursRange = remember(timedItems, schoolZone, endWithinDay, nextMidnight) {
        if (endWithinDay == null) {
            6..22
        } else {
            val startHours = timedItems.map {
                Instant.ofEpochMilli(it.startsAtEpochMillis).atZone(schoolZone).hour
            }
            val endHour = Instant.ofEpochMilli(minOf(endWithinDay, nextMidnight - 1))
                .atZone(schoolZone).hour
            val latest = maxOf(startHours.max(), endHour)
            (startHours.min() - 1).coerceAtLeast(0)..(latest + 1).coerceAtMost(23)
        }
    }
    val hourBuckets = remember(timedItems, schoolZone) {
        timedItems.groupBy { item ->
            Instant.ofEpochMilli(item.startsAtEpochMillis)
                .atZone(schoolZone)
                .hour
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
            ),
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onPreviousDay) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Vorheriger Tag")
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = date.format(DateTimeFormatter.ofPattern("EEEE, dd.MM.yyyy", Locale.GERMAN)),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = dayStartEndText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onNextDay) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Nächster Tag")
                    }
                }

                if (date != today) {
                    TextButton(
                        onClick = onJumpToToday,
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Text("Heute")
                    }
                }

                OutlinedButton(
                    onClick = onAddEvent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text("Neuer Termin")
                }
            }
        }

        if (allDayItems.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                ),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Ganzer Tag",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    allDayItems.forEach { item ->
                        DayTimelineItemCard(
                            item = item,
                            schoolZone = schoolZone,
                            onEditEvent = onEditEvent,
                            onDeleteEvent = onDeleteEvent
                        )
                    }
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
            ),
            border = BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (timedItems.isEmpty()) {
                    Text(
                        text = "Keine Uhrzeit-Einträge für diesen Tag.",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    hoursRange.forEach { hour ->
                        val hourLabel = "%02d:00".format(hour)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = hourLabel,
                                modifier = Modifier.padding(top = 2.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(
                                modifier = Modifier
                                    .padding(start = 10.dp)
                                    .weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Spacer(modifier = Modifier.height(1.dp))
                                }
                                hourBuckets[hour].orEmpty().forEach { item ->
                                    DayTimelineItemCard(
                                        item = item,
                                        schoolZone = schoolZone,
                                        onEditEvent = onEditEvent,
                                        onDeleteEvent = onDeleteEvent
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayTimelineItemCard(
    item: CalendarTimelineItem,
    schoolZone: ZoneId,
    onEditEvent: (String) -> Unit,
    onDeleteEvent: (String) -> Unit
) {
    val manualEventId = if (item.kind == CalendarItemKind.EVENT && item.canDelete) {
        item.id.removePrefix("event-")
    } else {
        null
    }
    val containerColor = when (item.kind) {
        CalendarItemKind.EXAM -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        CalendarItemKind.LESSON -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.42f)
        CalendarItemKind.EVENT -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f)
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        tonalElevation = 1.dp,
        border = BorderStroke(
            1.dp,
            when (item.kind) {
                CalendarItemKind.EXAM -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                CalendarItemKind.LESSON -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f)
                CalendarItemKind.EVENT -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = formatCalendarItemTimeLabel(item, schoolZone),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            item.location?.takeIf { it.isNotBlank() }?.let { location ->
                Text(
                    text = "Ort: $location",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (manualEventId != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onEditEvent(manualEventId) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("Bearbeiten")
                    }
                    OutlinedButton(
                        onClick = { onDeleteEvent(manualEventId) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                        Text("Löschen")
                    }
                }
            }
        }
    }
}

@Composable
private fun AddCustomEventDialog(
    initialStartsAtMillis: Long?,
    editingEvent: SchoolEvent?,
    onDismiss: () -> Unit,
    onSave: (SchoolEvent) -> Unit
) {
    val context = LocalContext.current
    val schoolZone = SchoolTime.schoolZone
    val now = remember { SchoolTime.nowMillis() }
    val initialStart = remember(editingEvent, initialStartsAtMillis, now) {
        editingEvent?.startsAtEpochMillis ?: initialStartsAtMillis ?: now
    }
    val initialDuration = remember(editingEvent) {
        editingEvent?.let { event ->
            ((event.endsAtEpochMillis - event.startsAtEpochMillis) / 60_000L)
                .coerceIn(5L, 720L)
                .toInt()
        } ?: 60
    }
    var title by rememberSaveable { mutableStateOf("") }
    var location by rememberSaveable { mutableStateOf("") }
    var startsAtMillis by rememberSaveable { mutableStateOf(initialStart) }
    var durationMinutesRaw by rememberSaveable { mutableStateOf("60") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var invalidPickerSelection by rememberSaveable { mutableStateOf(false) }

    fun applyPickerSelection(updated: Long?, message: String) {
        invalidPickerSelection = updated == null
        if (updated == null) {
            errorMessage = message
        } else {
            startsAtMillis = updated
            errorMessage = null
        }
    }

    LaunchedEffect(editingEvent?.id, initialStartsAtMillis) {
        title = editingEvent?.title.orEmpty()
        location = editingEvent?.location.orEmpty()
        startsAtMillis = initialStart
        durationMinutesRaw = initialDuration.toString()
        errorMessage = null
        invalidPickerSelection = false
    }

    val startDateText = Instant.ofEpochMilli(startsAtMillis).atZone(schoolZone)
        .format(DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMANY))
    val startTimeText = Instant.ofEpochMilli(startsAtMillis)
        .atZone(schoolZone)
        .toLocalTime()
        .format(DateTimeFormatter.ofPattern("HH:mm"))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingEvent != null) "Termin bearbeiten" else "Neuer Termin") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Titel") }
                )
                AppTextField(
                    value = location,
                    onValueChange = { location = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Ort (optional)") }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val schoolTime = schoolPickerTime(startsAtMillis)
                            DatePickerDialog(
                                context,
                                { _, year, month, dayOfMonth ->
                                    applyPickerSelection(
                                        agendaStartOnDate(startsAtMillis, year, month + 1, dayOfMonth),
                                        "Diese Uhrzeit gibt es an diesem Datum in Zürich nicht. Wähle zuerst eine andere Uhrzeit."
                                    )
                                },
                                schoolTime.year,
                                schoolTime.monthValue - 1,
                                schoolTime.dayOfMonth
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(startDateText)
                    }

                    OutlinedButton(
                        onClick = {
                            val schoolTime = schoolPickerTime(startsAtMillis)
                            TimePickerDialog(
                                context,
                                { _, hourOfDay, minute ->
                                    applyPickerSelection(
                                        agendaStartAtTime(startsAtMillis, hourOfDay, minute),
                                        "Diese Uhrzeit gibt es an diesem Datum in Zürich nicht. Wähle eine andere Uhrzeit."
                                    )
                                },
                                schoolTime.hour,
                                schoolTime.minute,
                                true
                            ).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(startTimeText)
                    }
                }

                AppTextField(
                    value = durationMinutesRaw,
                    onValueChange = { durationMinutesRaw = it.filter { ch -> ch.isDigit() }.take(4) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = KeyboardType.Number
                    ),
                    label = { Text("Dauer in Minuten") }
                )

                errorMessage?.let { error ->
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !invalidPickerSelection,
                onClick = {
                    val normalizedTitle = title.trim()
                    val durationMinutes = durationMinutesRaw.toIntOrNull()

                    if (normalizedTitle.isBlank()) {
                        errorMessage = "Bitte einen Titel eingeben."
                        return@TextButton
                    }
                    if (durationMinutes == null || durationMinutes !in 5..720) {
                        errorMessage = "Dauer muss zwischen 5 und 720 Minuten liegen."
                        return@TextButton
                    }
                    val createdEvent = buildSingleCustomEvent(
                        eventId = editingEvent?.id,
                        title = normalizedTitle,
                        location = location.trim().takeIf { it.isNotBlank() },
                        startsAtEpochMillis = startsAtMillis,
                        durationMinutes = durationMinutes,
                        schoolZone = schoolZone
                    )
                    onSave(createdEvent)
                }
            ) {
                Text("Speichern")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

private fun buildSingleCustomEvent(
    eventId: String?,
    title: String,
    location: String?,
    startsAtEpochMillis: Long,
    durationMinutes: Int,
    schoolZone: ZoneId
): SchoolEvent {
    val baseStart = Instant.ofEpochMilli(startsAtEpochMillis).atZone(schoolZone)
    val seed = SchoolTime.nowMillis()
    val end = baseStart.plusMinutes(durationMinutes.toLong())
    return SchoolEvent(
        id = eventId ?: "manual-event:$seed",
        title = title,
        type = SchoolEventType.OTHER,
        location = location,
        startsAtEpochMillis = baseStart.toInstant().toEpochMilli(),
        endsAtEpochMillis = end.toInstant().toEpochMilli(),
        isAllDay = false,
        source = "manual"
    )
}

@Composable
private fun CalendarTimelineCard(
    item: CalendarTimelineItem,
    schoolZone: ZoneId,
    onDeleteCustomEvent: (String) -> Unit
) {
    val badgeColor = when (item.kind) {
        CalendarItemKind.EXAM -> MaterialTheme.colorScheme.primary
        CalendarItemKind.LESSON -> MaterialTheme.colorScheme.tertiary
        CalendarItemKind.EVENT -> eventTypeColor(item.eventType)
    }
    val badgeLabel = when (item.kind) {
        CalendarItemKind.EXAM -> "Prüfung"
        CalendarItemKind.LESSON -> "Lektion"
        CalendarItemKind.EVENT -> eventTypeLabel(item.eventType)
    }
    val containerColor = MaterialTheme.colorScheme.surface

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(
            1.dp,
            badgeColor.copy(alpha = 0.18f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = badgeColor.copy(alpha = 0.14f),
                shape = MaterialTheme.shapes.small
            ) {
                Text(
                    text = badgeLabel,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = badgeColor
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (item.canDelete) {
                    IconButton(
                        onClick = { onDeleteCustomEvent(item.id.removePrefix("event-")) }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Event löschen"
                        )
                    }
                }
            }

            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val timeLabel = formatCalendarItemTimeLabel(item, schoolZone)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (item.isAllDay) Icons.Outlined.CalendarToday else Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 6.dp)
                )
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            item.location?.takeIf { it.isNotBlank() }?.let { location ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        text = location,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (item.kind == CalendarItemKind.EXAM) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = formatCountdown(item.startsAtEpochMillis),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }
    }
}

private fun formatCalendarItemTimeLabel(item: CalendarTimelineItem, schoolZone: ZoneId): String =
    formatAgendaTimeLabel(item.startsAtEpochMillis, item.endsAtEpochMillis, item.isAllDay, schoolZone)

internal fun formatAgendaTimeLabel(
    startsAtMillis: Long,
    endsAtMillis: Long?,
    isAllDay: Boolean,
    schoolZone: ZoneId
): String {
    if (isAllDay) return formatAllDayLabel(agendaLocalDays(startsAtMillis, endsAtMillis, true, schoolZone))
    val start = Instant.ofEpochMilli(startsAtMillis).atZone(schoolZone)
    val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.", Locale.GERMANY)
    val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.GERMANY)
    val startLabel = "${start.format(dateFormatter)} · ${start.format(timeFormatter)}"
    if (endsAtMillis == null) return startLabel
    val end = Instant.ofEpochMilli(endsAtMillis).atZone(schoolZone)
    val endLabel = if (start.toLocalDate() == end.toLocalDate()) end.format(timeFormatter)
        else "${end.format(dateFormatter)} · ${end.format(timeFormatter)}"
    return "$startLabel – $endLabel"
}

@Composable
private fun EventEmptyState(
    hasIcalUrl: Boolean,
    importEventsEnabled: Boolean,
    onOpenIcalImport: () -> Unit,
    onEnableEventsImportAndSync: () -> Unit,
    onAddEvent: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        item("study-agenda-empty-heading") {
            StudyWorldHeader("Agenda", "Deine Termine auf einen Blick", illustrated = false, scene = StudyScene.AGENDA)
        }
        item("events-empty") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CalendarToday,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Dein Kalender ist leer",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (hasIcalUrl) {
                            "Kalender aktualisieren oder Termin anlegen."
                        } else {
                            "Termin anlegen oder Schulkalender importieren."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onAddEvent, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Text("Neuer Termin", modifier = Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(onClick = onOpenIcalImport) {
                        Text(if (hasIcalUrl) "iCal aktualisieren" else "iCal hinzufügen")
                    }
                    if (hasIcalUrl && !importEventsEnabled) {
                        OutlinedButton(onClick = onEnableEventsImportAndSync) {
                            Text("Events aktivieren + synchronisieren")
                        }
                    }
                }
            }
        }
    }
}

private fun eventTypeLabel(type: SchoolEventType?): String {
    return when (type) {
        SchoolEventType.HOLIDAY -> "Ferien"
        SchoolEventType.DEADLINE -> "Abgabe"
        SchoolEventType.INFO -> "Info"
        SchoolEventType.SCHOOL -> "Anlass"
        else -> "Event"
    }
}

@Composable
private fun eventTypeColor(type: SchoolEventType?): Color {
    return when (type) {
        SchoolEventType.HOLIDAY -> MaterialTheme.colorScheme.secondary
        SchoolEventType.DEADLINE -> MaterialTheme.colorScheme.error
        SchoolEventType.INFO -> MaterialTheme.colorScheme.tertiary
        SchoolEventType.SCHOOL -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
}

internal fun agendaLocalDays(
    startsAtMillis: Long,
    endsAtMillis: Long?,
    isAllDay: Boolean,
    zoneId: ZoneId
): ClosedRange<LocalDate> {
    val startDate = Instant.ofEpochMilli(startsAtMillis).atZone(zoneId).toLocalDate()
    // Date-only events cover every local day in [start, end). A start without a
    // valid end, and a timed item, stay on their original start date.
    val endDateInclusive = if (isAllDay && endsAtMillis != null && endsAtMillis > startsAtMillis) {
        Instant.ofEpochMilli(endsAtMillis).minusNanos(1).atZone(zoneId).toLocalDate()
    } else startDate
    return startDate..endDateInclusive
}

private fun formatAllDayLabel(days: ClosedRange<LocalDate>): String {
    val startDate = days.start
    val endDateInclusive = days.endInclusive
    val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.", Locale.GERMANY)
    return if (startDate == endDateInclusive) {
        "${startDate.format(dateFormatter)} · Ganztägig"
    } else {
        "${startDate.format(dateFormatter)} – ${endDateInclusive.format(dateFormatter)} · Ganztägig"
    }
}
