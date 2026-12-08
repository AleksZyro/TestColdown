package com.andrin.examcountdown.data

import com.andrin.examcountdown.model.SchoolEvent
import com.andrin.examcountdown.model.SchoolEventType
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SchoolEventImportResult(
    val events: List<SchoolEvent>,
    val message: String
)

class SchoolEventIcalImporter(
    private val nowProvider: () -> Long = System::currentTimeMillis
) {
    private val schoolZone: ZoneId = ZoneId.of("Europe/Zurich")
    private val wholeDayDuration = Regex("""\+?P([0-9]+)([DW])""", RegexOption.IGNORE_CASE)
    private val timedCalendarDuration = Regex("""\+?P(?:([0-9]+)W|([0-9]+)D(T.+)?)""", RegexOption.IGNORE_CASE)

    suspend fun importFromUrl(url: String): SchoolEventImportResult = withContext(Dispatchers.IO) {
        val normalizedUrl = normalizeAndValidateIcalUrl(url)
        val raw = IcalHttpClient.download(normalizedUrl)
        importFromRawInternal(raw)
    }

    internal suspend fun importFromRaw(raw: String): SchoolEventImportResult = withContext(Dispatchers.Default) {
        importFromRawInternal(raw)
    }

    private fun importFromRawInternal(raw: String): SchoolEventImportResult {
        val now = nowProvider()
        val currentDate = Instant.ofEpochMilli(now).atZone(schoolZone).toLocalDate()
        val windowStart = currentDate
            .atStartOfDay(schoolZone)
            .toInstant()
            .toEpochMilli()
        val windowEnd = currentDate
            .plusDays(180)
            .atTime(23, 59, 59)
            .atZone(schoolZone)
            .toInstant()
            .toEpochMilli()

        val parsed = parseIcalEvents(raw)
            .filter { event ->
                event.endsAtEpochMillis > now &&
                    event.startsAtEpochMillis <= windowEnd &&
                    event.endsAtEpochMillis >= windowStart &&
                    isEventLike(event)
            }
            .sortedBy { it.startsAtEpochMillis }

        if (parsed.isEmpty()) {
            return SchoolEventImportResult(
                events = emptyList(),
                message = "Keine kommenden Events im iCal gefunden."
            )
        }

        val imported = parsed.map { event ->
            SchoolEvent(
                id = event.instance?.storageId() ?: "ical-event:${event.idSeed}".replace("\\s+".toRegex(), "_"),
                title = normalizeGermanWords(event.summary).take(160),
                type = classifyEventType(event),
                location = event.location
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?.let(::normalizeGermanWords)
                    ?.take(180),
                description = event.description
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?.let(::normalizeGermanWords)
                    ?.take(600),
                startsAtEpochMillis = event.startsAtEpochMillis,
                endsAtEpochMillis = event.endsAtEpochMillis,
                isAllDay = event.startsAtIsDateOnly || event.endsAtIsDateOnly,
                source = if (event.uid.orEmpty().contains("@centerboard.ch", ignoreCase = true)) {
                    "schulNetz"
                } else {
                    "iCal"
                }
            )
        }
            .distinctBy { it.id }

        return SchoolEventImportResult(
            events = imported,
            message = "${imported.size} Events synchronisiert."
        )
    }

    private data class ParsedDateTime(
        val epochMillis: Long,
        val isDateOnly: Boolean
    )

    private data class InstanceKey(val uid: String, val original: ParsedDateTime) {
        fun storageId(): String {
            // UID and original recurrence position are independent of later DTSTART changes.
            val name = "$uid\u0000${original.isDateOnly}:${original.epochMillis}"
            return "ical-event:instance:${UUID.nameUUIDFromBytes(name.toByteArray(Charsets.UTF_8))}"
        }
    }

    private data class InstanceRevision(val sequence: Int, val event: ParsedIcalEvent?)

    private data class ParsedIcalEvent(
        val uid: String?,
        val idSeed: String,
        val instance: InstanceKey?,
        val isSeriesMaster: Boolean,
        val summary: String,
        val description: String?,
        val location: String?,
        val startsAtEpochMillis: Long,
        val endsAtEpochMillis: Long,
        val startsAtIsDateOnly: Boolean,
        val endsAtIsDateOnly: Boolean
    )

    private fun parseIcalEvents(raw: String): List<ParsedIcalEvent> {
        val lines = unfoldIcalLines(raw)
        val events = mutableListOf<ParsedIcalEvent>()
        val revisions = linkedMapOf<InstanceKey, InstanceRevision>()

        var inEvent = false
        var cancelled = false
        var uid: String? = null
        var rawSummary: String? = null
        var description: String? = null
        var rawLocation: String? = null
        var startsAt: ParsedDateTime? = null
        var startZone: ZoneId = schoolZone
        var endsAt: ParsedDateTime? = null
        var durationValue: String? = null
        var recurrenceId: ParsedDateTime? = null
        var sequence = 0
        var hasSeriesRule = false

        latestStandaloneIcalEventLines(lines) { start, end, duration ->
            val startDate = parseDateTime(start.value, start.params["TZID"], start.params["VALUE"])
                ?: return@latestStandaloneIcalEventLines false
            val endDate = eventEnd(
                startDate,
                end?.let { parseDateTime(it.value, it.params["TZID"], it.params["VALUE"]) },
                duration,
                timedSourceZone(start.value, start.params["TZID"])
            )
            endDate != null && endDate.epochMillis > startDate.epochMillis
        }.forEach { line ->
            when (line) {
                "BEGIN:VEVENT" -> {
                    inEvent = true
                    cancelled = false
                    uid = null
                    rawSummary = null
                    description = null
                    rawLocation = null
                    startsAt = null
                    startZone = schoolZone
                    endsAt = null
                    durationValue = null
                    recurrenceId = null
                    sequence = 0
                    hasSeriesRule = false
                }

                "END:VEVENT" -> {
                    if (!inEvent) return@forEach
                    val instance = uid?.takeIf { it.isNotBlank() }?.let { seriesUid ->
                        recurrenceId?.let { InstanceKey(seriesUid, it) }
                    }
                    val start = startsAt
                    val end = start?.let { eventEnd(it, endsAt, durationValue, startZone) }

                    // Reject unusable updates before they can erase an earlier occurrence.
                    // A real cancellation is still handled separately without a schedule.
                    val validRevision = instance == null || (start != null && end != null &&
                        end.epochMillis > start.epochMillis &&
                        (start.isDateOnly || end.isDateOnly || hasVisibleTimedDuration(start.epochMillis, end.epochMillis)))
                    val summary = rawSummary?.let(::decodeIcalText)
                    val parsed = if (!cancelled && validRevision && start != null && end != null && !summary.isNullOrBlank()) {
                        ParsedIcalEvent(
                            uid = uid,
                            idSeed = uid?.takeIf { it.isNotBlank() }
                                ?: "${legacyIcalIdentityText(rawSummary.orEmpty())}|${start.epochMillis}|${end.epochMillis}|" +
                                    legacyIcalIdentityText(rawLocation.orEmpty()),
                            instance = instance,
                            isSeriesMaster = hasSeriesRule && instance == null,
                            summary = summary.orEmpty(),
                            description = description,
                            location = rawLocation?.let(::decodeIcalText),
                            startsAtEpochMillis = start.epochMillis,
                            endsAtEpochMillis = end.epochMillis,
                            startsAtIsDateOnly = start.isDateOnly,
                            endsAtIsDateOnly = end.isDateOnly
                        )
                    } else null
                    if (instance == null) {
                        if (parsed != null) events += parsed
                    } else if (parsed != null || cancelled) {
                        val old = revisions[instance]
                        if (old == null || sequence > old.sequence || (sequence == old.sequence && cancelled)) {
                            revisions[instance] = InstanceRevision(sequence, parsed)
                        }
                    }
                    inEvent = false
                }

                else -> {
                    if (!inEvent) return@forEach

                    val (key, value, params) = parseIcalContentLine(line) ?: return@forEach

                    when (key) {
                        "UID" -> uid = legacyIcalIdentityText(value)
                        "STATUS" -> cancelled = cancelled || value.trim().equals("CANCELLED", ignoreCase = true)
                        "SUMMARY" -> rawSummary = value
                        "DESCRIPTION" -> description = decodeIcalText(value)
                        "LOCATION" -> rawLocation = value
                        "DTSTART" -> {
                            startsAt = parseDateTime(value, params["TZID"], params["VALUE"])
                            startZone = timedSourceZone(value, params["TZID"])
                        }

                        "DTEND" -> endsAt = parseDateTime(
                            value = value,
                            tzid = params["TZID"],
                            valueType = params["VALUE"]
                        )

                        "DURATION" -> durationValue = value
                        "RECURRENCE-ID" -> recurrenceId = parseDateTime(value, params["TZID"], params["VALUE"])
                        "SEQUENCE" -> sequence = value.trim().toIntOrNull()?.takeIf { it >= 0 } ?: 0
                        "RRULE", "RDATE" -> hasSeriesRule = true
                    }
                }
            }
        }

        // Keep only explicitly supplied points on the recurrence timeline. If an override
        // targets the master DTSTART itself, it replaces that displayed occurrence.
        val survivingBase = events.filterNot { event ->
            event.isSeriesMaster && event.uid?.let {
                InstanceKey(it, ParsedDateTime(event.startsAtEpochMillis, event.startsAtIsDateOnly)) in revisions
            } == true
        }
        return survivingBase + revisions.values.mapNotNull { it.event }
    }

    private fun isEventLike(event: ParsedIcalEvent): Boolean {
        if (event.summary.isBlank()) return false

        val uid = event.uid.orEmpty().lowercase(Locale.ROOT)
        val text = listOf(
            uid,
            event.summary,
            event.description.orEmpty(),
            event.location.orEmpty()
        )
            .joinToString(" ")
            .lowercase(Locale.ROOT)

        if (looksLikeGenericIcalExam(event.summary, event.description)) return false

        val isCenterboard = uid.contains("@centerboard.ch")
        val isCenterboardExam = uid.contains("etp_") || uid.contains("pruefung@centerboard.ch")
        if (isCenterboardExam) return false

        val lessonKeywords = listOf(
            "lektion", "unterricht", "stundenplan", "doppellektion", "fachstunde"
        )
        val looksLikeLesson = isCenterboard &&
            !uid.contains("ett_") &&
            !uid.contains("termin@centerboard.ch") &&
            !event.startsAtIsDateOnly &&
            !event.endsAtIsDateOnly &&
            !lessonKeywords.any { keyword -> text.contains(keyword) } &&
            (event.endsAtEpochMillis - event.startsAtEpochMillis) in (20L * 60L * 1000L)..(8L * 60L * 60L * 1000L)
        if (looksLikeLesson) return false

        return event.startsAtIsDateOnly || event.endsAtIsDateOnly ||
            hasVisibleTimedDuration(event.startsAtEpochMillis, event.endsAtEpochMillis)
    }

    private fun hasVisibleTimedDuration(start: Long, end: Long): Boolean = end - start >= 10L * 60L * 1000L

    private fun classifyEventType(event: ParsedIcalEvent): SchoolEventType {
        val text = listOf(
            event.summary,
            event.description.orEmpty(),
            event.location.orEmpty(),
            event.uid.orEmpty()
        )
            .joinToString(" ")
            .lowercase(Locale.ROOT)

        return when {
            listOf("ferien", "urlaub", "holiday", "schulfrei", "unterrichtsfrei").any { text.contains(it) } -> {
                SchoolEventType.HOLIDAY
            }

            listOf("abgabe", "deadline", "einsendeschluss", "anmeldeschluss").any { text.contains(it) } -> {
                SchoolEventType.DEADLINE
            }

            listOf("info", "elternabend", "sprechstunde", "mitteilung").any { text.contains(it) } -> {
                SchoolEventType.INFO
            }

            listOf("anlass", "event", "ausflug", "projektwoche", "sporttag", "kultur").any { text.contains(it) } -> {
                SchoolEventType.SCHOOL
            }

            else -> SchoolEventType.OTHER
        }
    }

    private fun unfoldIcalLines(raw: String): List<String> {
        val normalized = raw.replace("\r\n", "\n")
        val output = mutableListOf<String>()

        normalized.lines().forEach { line ->
            if ((line.startsWith(" ") || line.startsWith("\t")) && output.isNotEmpty()) {
                output[output.lastIndex] = output.last() + line.trimStart()
            } else {
                output += line
            }
        }

        return output
    }

    private fun parseDateTime(value: String, tzid: String?, valueType: String?): ParsedDateTime? {
        if (valueType.equals("DATE", ignoreCase = true) || value.length == 8) {
            return runCatching {
                val date = LocalDate.parse(value, DateTimeFormatter.BASIC_ISO_DATE)
                ParsedDateTime(
                    epochMillis = date.atStartOfDay(resolveZone(tzid)).toInstant().toEpochMilli(),
                    isDateOnly = true
                )
            }.getOrNull()
        }

        return parseIcalTimedMillis(value) { resolveZone(tzid) }
            ?.let { ParsedDateTime(it, isDateOnly = false) }
    }

    private fun eventEnd(
        start: ParsedDateTime,
        explicitEnd: ParsedDateTime?,
        duration: String?,
        startZone: ZoneId
    ): ParsedDateTime? {
        if (explicitEnd != null) return explicitEnd
        if (!start.isDateOnly) {
            return duration?.let { timedDurationEnd(start.epochMillis, it.trim(), startZone) }
                ?.let { ParsedDateTime(it, isDateOnly = false) }
        }

        val days = if (duration == null) 1L else {
            // DATE starts use nominal calendar days/weeks (RFC 5545 §§3.3.6, 3.6.1).
            // An invalid explicit duration is not the same as an omitted duration.
            val match = wholeDayDuration.matchEntire(duration.trim()) ?: return null
            val count = match.groupValues[1].toLongOrNull()?.takeIf { it > 0 } ?: return null
            if (match.groupValues[2].equals("W", ignoreCase = true)) {
                runCatching { Math.multiplyExact(count, 7L) }.getOrNull() ?: return null
            } else count
        }
        return runCatching {
            val end = Instant.ofEpochMilli(start.epochMillis)
                .atZone(schoolZone).toLocalDate().plusDays(days).atStartOfDay(schoolZone)
            ParsedDateTime(end.toInstant().toEpochMilli(), isDateOnly = true)
        }.getOrNull()
    }

    private fun timedSourceZone(value: String, tzid: String?): ZoneId =
        if (value.endsWith("Z")) ZoneOffset.UTC else resolveZone(tzid)

    private fun timedDurationEnd(start: Long, duration: String, zone: ZoneId): Long? {
        val nominal = timedCalendarDuration.matchEntire(duration)
        val elapsedPart = when {
            nominal != null -> nominal.groupValues[3]
            duration.startsWith("PT", ignoreCase = true) -> duration.drop(1)
            duration.startsWith("+PT", ignoreCase = true) -> duration.drop(2)
            else -> return null
        }
        if (elapsedPart.any { it == '-' || it == '+' }) return null
        return runCatching {
            val days = when {
                nominal == null -> 0L
                nominal.groupValues[1].isNotEmpty() -> Math.multiplyExact(nominal.groupValues[1].toLong(), 7L)
                else -> nominal.groupValues[2].toLong()
            }
            val elapsed = if (elapsedPart.isEmpty()) Duration.ZERO else Duration.parse("P$elapsedPart")
            if (days == 0L && elapsed.isZero) return null
            val instant = Instant.ofEpochMilli(start)
            // RFC 5545 §3.3.6: add nominal days in the start's timezone before adding elapsed time.
            val afterCalendar = if (days == 0L) instant else instant.atZone(zone).plusDays(days).toInstant()
            afterCalendar.plus(elapsed).toEpochMilli()
        }.getOrNull()
    }

    private fun resolveZone(tzid: String?): ZoneId {
        if (tzid.isNullOrBlank()) return schoolZone
        return runCatching { ZoneId.of(tzid) }.getOrDefault(schoolZone)
    }

    private fun normalizeGermanWords(input: String): String {
        var text = input
        text = replaceWordCaseInsensitive(text, "pruefungen", "Prüfungen")
        text = replaceWordCaseInsensitive(text, "pruefung", "Prüfung")
        text = replaceWordCaseInsensitive(text, "stundenplaene", "Stundenpläne")
        text = replaceWordCaseInsensitive(text, "stundenplan", "Stundenplan")
        text = replaceWordCaseInsensitive(text, "ueber", "über")
        return text
    }

    private fun replaceWordCaseInsensitive(input: String, from: String, replacement: String): String {
        val regex = Regex("\\b$from\\b", RegexOption.IGNORE_CASE)
        return regex.replace(input) { match ->
            val startsUpper = match.value.firstOrNull()?.isUpperCase() == true
            if (startsUpper) replacement else replacement.lowercase(Locale.ROOT)
        }
    }
}
