package com.andrin.examcountdown.data

import com.andrin.examcountdown.model.SchoolEvent
import com.andrin.examcountdown.model.SchoolEventType
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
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
            val seed = event.uid?.takeIf { it.isNotBlank() }
                ?: "${event.summary}|${event.startsAtEpochMillis}|${event.endsAtEpochMillis}|${event.location.orEmpty()}"
            SchoolEvent(
                id = event.instance?.storageId() ?: "ical-event:$seed".replace("\\s+".toRegex(), "_"),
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
        var summary: String? = null
        var description: String? = null
        var location: String? = null
        var startsAt: ParsedDateTime? = null
        var endsAt: ParsedDateTime? = null
        var durationMillis: Long? = null
        var recurrenceId: ParsedDateTime? = null
        var sequence = 0
        var hasSeriesRule = false

        latestStandaloneIcalEventLines(lines) { start, end, duration ->
            val startDate = parseDateTime(start.value, start.params["TZID"], start.params["VALUE"])
                ?: return@latestStandaloneIcalEventLines false
            val endDate = end?.let { parseDateTime(it.value, it.params["TZID"], it.params["VALUE"]) }
            val endMillis = endDate?.epochMillis
                ?: duration?.let(::parseDuration)?.let { startDate.epochMillis + it }
            (endMillis != null && endMillis > startDate.epochMillis) || (startDate.isDateOnly && endDate == null)
        }.forEach { line ->
            when (line) {
                "BEGIN:VEVENT" -> {
                    inEvent = true
                    cancelled = false
                    uid = null
                    summary = null
                    description = null
                    location = null
                    startsAt = null
                    endsAt = null
                    durationMillis = null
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
                    val end = endsAt
                        ?: start?.let { parsedStart ->
                            durationMillis?.let { parsedDuration ->
                                ParsedDateTime(
                                    epochMillis = parsedStart.epochMillis + parsedDuration,
                                    isDateOnly = false
                                )
                            }
                        }
                        ?: start?.takeIf { it.isDateOnly }?.let {
                            val nextDayStart = Instant.ofEpochMilli(it.epochMillis)
                                .atZone(schoolZone)
                                .toLocalDate()
                                .plusDays(1)
                                .atStartOfDay(schoolZone)
                                .toInstant()
                                .toEpochMilli()
                            ParsedDateTime(
                                epochMillis = nextDayStart,
                                isDateOnly = true
                            )
                        }

                    // Reject unusable updates before they can erase an earlier occurrence.
                    // A real cancellation is still handled separately without a schedule.
                    val validRevision = instance == null || (start != null && end != null &&
                        end.epochMillis > start.epochMillis &&
                        (start.isDateOnly || end.isDateOnly || hasVisibleTimedDuration(start.epochMillis, end.epochMillis)))
                    val parsed = if (!cancelled && validRevision && start != null && end != null && !summary.isNullOrBlank()) {
                        ParsedIcalEvent(
                            uid = uid,
                            instance = instance,
                            isSeriesMaster = hasSeriesRule && instance == null,
                            summary = summary.orEmpty(),
                            description = description,
                            location = location,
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
                        "UID" -> uid = unescapeIcalText(value)
                        "STATUS" -> cancelled = cancelled || value.trim().equals("CANCELLED", ignoreCase = true)
                        "SUMMARY" -> summary = unescapeIcalText(value)
                        "DESCRIPTION" -> description = unescapeIcalText(value)
                        "LOCATION" -> location = unescapeIcalText(value)
                        "DTSTART" -> startsAt = parseDateTime(
                            value = value,
                            tzid = params["TZID"],
                            valueType = params["VALUE"]
                        )

                        "DTEND" -> endsAt = parseDateTime(
                            value = value,
                            tzid = params["TZID"],
                            valueType = params["VALUE"]
                        )

                        "DURATION" -> durationMillis = parseDuration(value)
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

        val examKeywords = listOf(
            "prüfung", "pruefung", "test", "klausur", "exam", "quiz",
            "lernkontrolle", "nachprüfung", "nachpruefung"
        )
        if (examKeywords.any { keyword -> text.contains(keyword) }) return false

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

        if (value.endsWith("Z")) {
            val utcFormatter = DateTimeFormatterBuilder()
                .appendPattern("yyyyMMdd'T'HHmm")
                .optionalStart().appendPattern("ss").optionalEnd()
                .appendLiteral('Z')
                .toFormatter(Locale.ROOT)

            return runCatching {
                val localDateTime = LocalDateTime.parse(value, utcFormatter)
                ParsedDateTime(
                    epochMillis = localDateTime.toInstant(ZoneOffset.UTC).toEpochMilli(),
                    isDateOnly = false
                )
            }.getOrNull()
        }

        val localFormatter = DateTimeFormatterBuilder()
            .appendPattern("yyyyMMdd'T'HHmm")
            .optionalStart().appendPattern("ss").optionalEnd()
            .toFormatter(Locale.ROOT)

        return runCatching {
            val localDateTime = LocalDateTime.parse(value, localFormatter)
            ParsedDateTime(
                epochMillis = localDateTime.atZone(resolveZone(tzid)).toInstant().toEpochMilli(),
                isDateOnly = false
            )
        }.getOrNull()
    }

    private fun parseDuration(value: String): Long? {
        return runCatching { Duration.parse(value).toMillis() }.getOrNull()
    }

    private fun resolveZone(tzid: String?): ZoneId {
        if (tzid.isNullOrBlank()) return schoolZone
        return runCatching { ZoneId.of(tzid) }.getOrDefault(schoolZone)
    }

    private fun unescapeIcalText(value: String): String {
        return value
            .replace("\\n", "\n")
            .replace("\\N", "\n")
            .replace("\\,", ",")
            .replace("\\;", ";")
            .replace("\\\\", "\\")
            .trim()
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
