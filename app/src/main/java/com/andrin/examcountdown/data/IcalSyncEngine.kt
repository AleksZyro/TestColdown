package com.andrin.examcountdown.data

import android.content.Context
import com.andrin.examcountdown.domain.usecase.ComputeTimetableChangesUseCase
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.model.SchoolEvent
import com.andrin.examcountdown.model.TimetableLesson
import com.andrin.examcountdown.reminder.TimetableSyncNotificationManager
import com.andrin.examcountdown.widget.WidgetUpdater
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

data class IcalSyncResult(
    val examsImported: Int,
    val lessonsImported: Int,
    val eventsImported: Int,
    val changedLessons: Int,
    val movedLessons: Int,
    val roomChangedLessons: Int,
    val deltaNotModified: Boolean = false,
    val httpStatusCode: Int? = null,
    val durationMillis: Long? = null,
    val hasUnexpandedRecurrences: Boolean = false
) {
    fun summaryText(): String {
        if (deltaNotModified) {
            return "Keine Änderungen seit letztem Sync (Delta-Sync)."
        }
        return buildString {
            append("$examsImported Prüfungen und $lessonsImported Lektionen synchronisiert.")
            if (eventsImported > 0) {
                append(" $eventsImported Events synchronisiert.")
            }
            if (changedLessons > 0) {
                append(" $changedLessons Änderung")
                if (changedLessons != 1) append("en")
                append(" erkannt.")
            }
        }
    }
}

internal fun formatIcalConnectionPreview(
    exams: Int,
    lessons: Int,
    events: Int,
    includeEvents: Boolean,
    links: Int,
    hasUnexpandedRecurrences: Boolean
): String = buildString {
    val eventsInfo = if (includeEvents) " und $events Events" else ""
    val linkInfo = if (links > 1) " aus $links Links" else ""
    append("Verbindung erfolgreich. $exams Prüfungen, $lessons Lektionen$eventsInfo$linkInfo gefunden.")
    if (hasUnexpandedRecurrences) {
        append("\nSerienregeln erkannt. Wiederholungen und Ausnahmen werden nicht berechnet. Prüfe den Originalkalender.")
    }
}

class IcalSyncEngine(
    private val context: Context,
    private val repository: ExamRepository = ExamRepository(context.applicationContext)
) {
    private val appContext = context.applicationContext
    private val examImporter = IcalImporter()
    private val timetableImporter = TimetableIcalImporter()
    private val eventImporter = SchoolEventIcalImporter()
    private val computeTimetableChanges = ComputeTimetableChangesUseCase()

    suspend fun syncFromUrl(
        url: String,
        emitChangeNotification: Boolean,
        importEvents: Boolean? = null
    ): IcalSyncResult {
        val startedAt = System.currentTimeMillis()
        var httpStatusCode: Int? = null

        try {
            val normalizedUrl = normalizeAndValidateIcalUrl(url)
            val shouldImportEvents = importEvents ?: repository.readImportEventsEnabled()
            val cacheHeaders = repository.readIcalSyncCacheHeaders()
                .takeIf { it.importedEvents == shouldImportEvents } ?: IcalSyncCacheHeaders()
            val response = downloadWithRetry(
                url = normalizedUrl,
                cacheHeaders = cacheHeaders
            )
            httpStatusCode = response.httpStatusCode
            val receivedHeaders = IcalSyncCacheHeaders(
                etag = response.etag,
                lastModified = response.lastModified,
                importedEvents = shouldImportEvents
            )

            if (response.notModified) {
                // The bytes being unchanged does not rebuild a snapshot with a
                // newly selected import mode. Require an applicable prior response.
                if (cacheHeaders.etag.isNullOrBlank() && cacheHeaders.lastModified.isNullOrBlank()) {
                    throw IOException("Kalender ohne passenden gespeicherten Stand als unverändert gemeldet.")
                }
                repository.saveIcalSyncCacheHeaders(receivedHeaders)
                val duration = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
                val result = IcalSyncResult(
                    examsImported = 0,
                    lessonsImported = 0,
                    eventsImported = 0,
                    changedLessons = 0,
                    movedLessons = 0,
                    roomChangedLessons = 0,
                    deltaNotModified = true,
                    httpStatusCode = response.httpStatusCode,
                    durationMillis = duration
                )
                repository.markSyncSuccess(result.summaryText())
                repository.saveSyncDiagnostics(
                    SyncDiagnostics(
                        lastAttemptAtMillis = startedAt,
                        lastDurationMillis = duration,
                        lastHttpStatusCode = response.httpStatusCode,
                        lastDeltaNotModified = true
                    )
                )
                widgetUpdateHook(appContext)
                return result
            }

            val raw = response.body ?: throw IOException("Leere iCal-Antwort")
            val previousLessons = repository.readLessonsSnapshot()

            val examResult = examImporter.importFromRaw(raw)
            val timetableResult = timetableImporter.importFromRaw(raw)
            val eventsResult = if (shouldImportEvents) {
                eventImporter.importFromRaw(raw)
            } else {
                SchoolEventImportResult(events = emptyList(), message = "Event-Import deaktiviert.")
            }

            repository.replaceIcalSyncSnapshot(
                importedExams = examResult.exams,
                importedLessons = timetableResult.lessons,
                importedEvents = eventsResult.events
            )
            // A 304 can only reuse a response whose data was stored successfully.
            repository.saveIcalSyncCacheHeaders(receivedHeaders)
            widgetUpdateHook(appContext)

            val changes = computeTimetableChanges(previousLessons, timetableResult.lessons)
            val duration = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
            val result = IcalSyncResult(
                examsImported = examResult.exams.size,
                lessonsImported = timetableResult.lessons.size,
                eventsImported = eventsResult.events.size,
                changedLessons = changes.total,
                movedLessons = changes.movedCount,
                roomChangedLessons = changes.roomChangedCount,
                deltaNotModified = false,
                httpStatusCode = response.httpStatusCode,
                durationMillis = duration
            )

            repository.markSyncSuccess(result.summaryText())
            repository.saveSyncDiagnostics(
                SyncDiagnostics(
                    lastAttemptAtMillis = startedAt,
                    lastDurationMillis = duration,
                    lastHttpStatusCode = response.httpStatusCode,
                    lastDeltaNotModified = false,
                    importedExams = result.examsImported,
                    importedLessons = result.lessonsImported,
                    importedEvents = result.eventsImported,
                    changedLessons = result.changedLessons,
                    movedLessons = result.movedLessons,
                    roomChangedLessons = result.roomChangedLessons
                )
            )

            if (!changes.isFirstSync && changes.entries.isNotEmpty()) {
                repository.appendTimetableChanges(changes.entries)
            }

            if (emitChangeNotification && !changes.isFirstSync && changes.total > 0) {
                TimetableSyncNotificationManager.showChangedLessons(
                    context = appContext,
                    changedCount = changes.total,
                    movedCount = changes.movedCount,
                    roomChangedCount = changes.roomChangedCount
                )
            }

            return result
        } catch (exception: Exception) {
            val duration = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
            repository.saveSyncDiagnostics(
                SyncDiagnostics(
                    lastAttemptAtMillis = startedAt,
                    lastDurationMillis = duration,
                    lastHttpStatusCode = httpStatusCode ?: extractHttpStatusCode(exception.message),
                    lastDeltaNotModified = false,
                    lastErrorReason = toSyncErrorMessage(exception)
                )
            )
            throw exception
        }
    }

    suspend fun syncFromUrls(
        urls: List<String>,
        emitChangeNotification: Boolean,
        importEvents: Boolean? = null
    ): IcalSyncResult {
        val normalizedUrls = urls
            .map { normalizeAndValidateIcalUrl(it) }
            .distinct()
            .take(ExamRepository.MAX_ICAL_URLS)
        require(normalizedUrls.isNotEmpty()) { "Bitte mindestens eine iCal-URL eingeben." }

        if (normalizedUrls.size == 1) {
            return syncFromUrl(
                url = normalizedUrls.first(),
                emitChangeNotification = emitChangeNotification,
                importEvents = importEvents
            )
        }

        val startedAt = System.currentTimeMillis()

        try {
            val shouldImportEvents = importEvents ?: repository.readImportEventsEnabled()
            val previousLessons = repository.readLessonsSnapshot()
            val importedExams = mutableListOf<Exam>()
            val importedLessons = mutableListOf<TimetableLesson>()
            val importedEvents = mutableListOf<SchoolEvent>()

            // Delta headers are per URL. For multi-source sync we use full fetches.
            repository.saveIcalSyncCacheHeaders(IcalSyncCacheHeaders())

            normalizedUrls.forEach { sourceUrl ->
                val response = downloadWithRetry(
                    url = sourceUrl,
                    cacheHeaders = IcalSyncCacheHeaders()
                )
                val raw = response.body ?: throw IOException("Leere iCal-Antwort")

                importedExams += examImporter.importFromRaw(raw).exams
                importedLessons += timetableImporter.importFromRaw(raw).lessons
                if (shouldImportEvents) {
                    importedEvents += eventImporter.importFromRaw(raw).events
                }
            }

            val mergedExams = mergeIcalExams(importedExams)
            val mergedLessons = dedupeLessons(importedLessons)
            val mergedEvents = dedupeEvents(importedEvents)

            repository.replaceIcalSyncSnapshot(
                importedExams = mergedExams,
                importedLessons = mergedLessons,
                importedEvents = mergedEvents
            )
            widgetUpdateHook(appContext)

            val changes = computeTimetableChanges(previousLessons, mergedLessons)
            val duration = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
            val result = IcalSyncResult(
                examsImported = mergedExams.size,
                lessonsImported = mergedLessons.size,
                eventsImported = mergedEvents.size,
                changedLessons = changes.total,
                movedLessons = changes.movedCount,
                roomChangedLessons = changes.roomChangedCount,
                deltaNotModified = false,
                httpStatusCode = null,
                durationMillis = duration
            )

            repository.markSyncSuccess("${result.summaryText()} (${normalizedUrls.size} Links)")
            repository.saveSyncDiagnostics(
                SyncDiagnostics(
                    lastAttemptAtMillis = startedAt,
                    lastDurationMillis = duration,
                    lastDeltaNotModified = false,
                    importedExams = result.examsImported,
                    importedLessons = result.lessonsImported,
                    importedEvents = result.eventsImported,
                    changedLessons = result.changedLessons,
                    movedLessons = result.movedLessons,
                    roomChangedLessons = result.roomChangedLessons
                )
            )

            if (!changes.isFirstSync && changes.entries.isNotEmpty()) {
                repository.appendTimetableChanges(changes.entries)
            }

            if (emitChangeNotification && !changes.isFirstSync && changes.total > 0) {
                TimetableSyncNotificationManager.showChangedLessons(
                    context = appContext,
                    changedCount = changes.total,
                    movedCount = changes.movedCount,
                    roomChangedCount = changes.roomChangedCount
                )
            }

            return result
        } catch (exception: Exception) {
            val duration = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
            repository.saveSyncDiagnostics(
                SyncDiagnostics(
                    lastAttemptAtMillis = startedAt,
                    lastDurationMillis = duration,
                    lastDeltaNotModified = false,
                    lastErrorReason = toSyncErrorMessage(exception)
                )
            )
            throw exception
        }
    }

    private suspend fun downloadWithRetry(
        url: String,
        cacheHeaders: IcalSyncCacheHeaders
    ): IcalHttpResponse {
        val maxAttempts = 2
        var attempt = 0
        var lastError: Exception? = null

        while (attempt < maxAttempts) {
            try {
                return withContext(Dispatchers.IO) {
                    IcalHttpClient.download(
                        url = url,
                        previousEtag = cacheHeaders.etag,
                        previousLastModified = cacheHeaders.lastModified
                    )
                }
            } catch (exception: Exception) {
                lastError = exception
                val shouldRetry = attempt < (maxAttempts - 1) && isRetryableSyncException(exception)
                if (!shouldRetry) throw exception
                delay(700L * (attempt + 1))
                attempt += 1
            }
        }
        throw lastError ?: IOException("Unbekannter Sync-Fehler")
    }

    private fun isRetryableSyncException(exception: Exception): Boolean {
        if (exception is SocketTimeoutException || exception is ConnectException) {
            return true
        }
        if (exception !is IOException || exception is IcalResponseTooLargeException) {
            return false
        }

        val raw = exception.message.orEmpty().uppercase()
        if (raw.contains("HTTP-4")) return false
        if (raw.contains("ZU VIELE WEITERLEITUNGEN")) return false
        return true
    }

    suspend fun testConnection(url: String, importEvents: Boolean? = null): IcalSyncResult {
        val normalizedUrl = normalizeAndValidateIcalUrl(url)
        val response = withContext(Dispatchers.IO) {
            IcalHttpClient.download(
                url = normalizedUrl,
                previousEtag = null,
                previousLastModified = null
            )
        }
        val raw = response.body ?: throw IOException("Leere iCal-Antwort")
        val shouldImportEvents = importEvents ?: repository.readImportEventsEnabled()
        val examResult = examImporter.importFromRaw(raw, inspectRecurrences = true)
        val timetableResult = timetableImporter.importFromRaw(raw)
        val eventsResult = if (shouldImportEvents) {
            eventImporter.importFromRaw(raw)
        } else {
            SchoolEventImportResult(events = emptyList(), message = "Event-Import deaktiviert.")
        }

        return IcalSyncResult(
            examsImported = examResult.exams.size,
            lessonsImported = timetableResult.lessons.size,
            eventsImported = eventsResult.events.size,
            changedLessons = 0,
            movedLessons = 0,
            roomChangedLessons = 0,
            deltaNotModified = false,
            httpStatusCode = response.httpStatusCode,
            hasUnexpandedRecurrences = examResult.hasUnexpandedRecurrences
        )
    }

    private fun extractHttpStatusCode(message: String?): Int? {
        val raw = message.orEmpty()
        val match = Regex("HTTP-(\\d{3})").find(raw) ?: return null
        return match.groupValues.getOrNull(1)?.toIntOrNull()
    }

    private fun dedupeLessons(items: List<TimetableLesson>): List<TimetableLesson> {
        return items
            .distinctBy { it.id }
            .distinctBy { lesson ->
                "${lesson.title.trim().lowercase()}|${lesson.startsAtEpochMillis}|${lesson.endsAtEpochMillis}|${lesson.location.orEmpty().trim().lowercase()}"
            }
            .sortedBy { it.startsAtEpochMillis }
    }

    private fun dedupeEvents(items: List<SchoolEvent>): List<SchoolEvent> {
        return items
            .distinctBy { it.id }
            .distinctBy { event ->
                "${event.title.trim().lowercase()}|${event.startsAtEpochMillis}|${event.endsAtEpochMillis}|${event.location.orEmpty().trim().lowercase()}|${event.type.name}"
            }
            .sortedBy { it.startsAtEpochMillis }
    }

    companion object {
        @Volatile
        internal var widgetUpdateHook: (Context) -> Unit = { context ->
            WidgetUpdater.updateAll(context)
        }

        internal fun resetWidgetUpdateHookForTest() {
            widgetUpdateHook = { context ->
                WidgetUpdater.updateAll(context)
            }
        }
    }
}
