package com.andrin.examcountdown.reminder

import android.content.Context
import android.util.Log
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import com.andrin.examcountdown.BuildConfig
import com.andrin.examcountdown.R
import com.andrin.examcountdown.data.ExamRepository
import com.andrin.examcountdown.data.QuietHoursConfig
import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.worker.ExamReminderWorker
import com.andrin.examcountdown.worker.ReminderClockChangeWorker
import java.io.IOException
import java.security.MessageDigest
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object ExamReminderScheduler {
    private val scheduleMutex = Mutex()
    private val versionResyncMutex = Mutex()
    suspend fun scheduleExamReminder(
        context: Context,
        exam: Exam,
        quietHoursOverride: QuietHoursConfig? = null
    ) = scheduleMutex.withLock {
        val appContext = context.applicationContext
        val repository = ExamRepository(appContext)
        val current = if (quietHoursOverride != null) exam else {
            repository.readSnapshotForReminder().firstOrNull { it.id == exam.id }
                ?: return@withLock
        }
        val quietHours = quietHoursOverride ?: repository.readQuietHoursConfig()
        scheduleReminder(appContext, current, quietHours)
    }

    private suspend fun scheduleReminder(
        appContext: Context,
        exam: Exam,
        quietHours: QuietHoursConfig
    ) {
        val triggers = resolveTriggerTimes(exam, quietHours)
        val workManager = WorkManager.getInstance(appContext)
        workManager.cancelAllWorkByTag(workTag(exam.id)).await()
        if (triggers.isEmpty()) return

        val now = System.currentTimeMillis()
        triggers.forEach { trigger ->
            if (trigger.triggerAtMillis <= now) return@forEach

            // The worker reads the current title and room from storage.
            val inputData = Data.Builder()
                .putString(ExamReminderWorker.KEY_EXAM_ID, exam.id)
                .putLong(ExamReminderWorker.KEY_STARTS_AT, exam.startsAtEpochMillis)
                .putString(
                    ExamReminderWorker.KEY_REMINDER_LABEL,
                    trigger.leadMinutes?.let { formatLeadTimeLabel(appContext, it) }
                        ?: appContext.getString(R.string.reminder_scheduled)
                )
                .build()

            val request = OneTimeWorkRequestBuilder<ExamReminderWorker>()
                .setInitialDelay(trigger.triggerAtMillis - now, TimeUnit.MILLISECONDS)
                .setInputData(inputData)
                .addTag(workTag(exam.id))
                .build()

            workManager.enqueueUniqueWork(
                deliverySlotName(exam.id, exam.startsAtEpochMillis, trigger.triggerAtMillis, snooze = false),
                ExistingWorkPolicy.REPLACE,
                request
            ).await()
        }
    }

    fun cancelExamReminder(context: Context, examId: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag(workTag(examId))
    }

    suspend fun clearStoredExamReminders(context: Context, examId: String) = scheduleMutex.withLock {
        val work = WorkManager.getInstance(context)
        work.cancelAllWorkByTag(workTag(examId)).await()
        // Keep deliberate snoozes during ordinary rescheduling.
        work.cancelUniqueWork(snoozeWorkName(examId)).await()
        work.cancelAllWorkByTag(quietDeliveryTag(examId)).await()
        ExamNotificationManager.dismissReminder(context, examId)
    }

    internal suspend fun deferDeliveryUntilQuietHoursEnd(
        context: Context,
        examId: String,
        startsAtMillis: Long,
        deliverAtMillis: Long,
        nowMillis: Long,
        snooze: Boolean
    ) {
        val data = Data.Builder()
            .putString(ExamReminderWorker.KEY_EXAM_ID, examId)
            .putLong(ExamReminderWorker.KEY_STARTS_AT, startsAtMillis)
            .putString(
                ExamReminderWorker.KEY_REMINDER_LABEL,
                context.getString(R.string.reminder_after_quiet_hours)
            )
            .putBoolean(ExamReminderWorker.KEY_SNOOZE, snooze)
            .build()
        val request = OneTimeWorkRequestBuilder<ExamReminderWorker>()
            .setInitialDelay((deliverAtMillis - nowMillis).coerceAtLeast(1L), TimeUnit.MILLISECONDS)
            .setInputData(data)
            .addTag(quietDeliveryTag(examId))
            .apply { if (snooze) addTag(quietSnoozeTag(examId)) }
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            deliverySlotName(examId, startsAtMillis, deliverAtMillis, snooze),
            ExistingWorkPolicy.KEEP,
            request
        ).await()
    }

    internal fun quietDeliveryTag(examId: String): String = "exam-reminder-quiet-tag-$examId"

    fun syncFromStoredExams(context: Context) {
        ReminderClockChangeWorker.enqueue(context.applicationContext)
    }

    fun reconcileAfterProcessStart(context: Context) {
        ReminderClockChangeWorker.enqueueStartup(context.applicationContext)
    }

    internal suspend fun replanStoredExams(context: Context, onlyIfChanged: Boolean = false) =
        scheduleMutex.withLock {
            val appContext = context.applicationContext
            val repository = ExamRepository(appContext)
            val quietHours = repository.readQuietHoursConfig()
            val exams = repository.readSnapshotForReminder()
            val fingerprint = reminderScheduleFingerprint(exams, quietHours, ZoneId.systemDefault())
            val state = appContext.getSharedPreferences("reminder_schedule_state", Context.MODE_PRIVATE)
            if (onlyIfChanged && state.getString("fingerprint", null) == fingerprint) {
                return@withLock
            }

            val ids = exams.mapTo(HashSet()) { it.id }
            val work = WorkManager.getInstance(appContext)
            for (removed in state.getStringSet("exam_ids", emptySet()).orEmpty() - ids) {
                work.cancelAllWorkByTag(workTag(removed)).await()
                work.cancelUniqueWork(snoozeWorkName(removed)).await()
                work.cancelAllWorkByTag(quietDeliveryTag(removed)).await()
                ExamNotificationManager.dismissReminder(appContext, removed)
            }
            for (exam in exams) scheduleReminder(appContext, exam, quietHours)
            if (!state.edit().putString("fingerprint", fingerprint).putStringSet("exam_ids", ids).commit()) {
                throw IOException("Gespeicherter Erinnerungsstand konnte nicht aktualisiert werden.")
            }
        }
    suspend fun syncFromStoredExamsIfNeeded(context: Context): Boolean {
        val appContext = context.applicationContext
        val state = appContext.getSharedPreferences(SCHEDULE_STATE_PREFERENCES, Context.MODE_PRIVATE)
        return try {
            syncOnlyIfVersionChanged(
                currentVersion = BuildConfig.VERSION_CODE,
                readVersion = { state.getInt(SCHEDULED_VERSION_KEY, -1) },
                sync = { replanStoredExams(appContext) },
                persistVersion = { version ->
                    state.edit().putInt(SCHEDULED_VERSION_KEY, version).commit()
                }
            )
        } catch (exception: Exception) {
            Log.e(TAG, "Could not complete versioned reminder resync", exception)
            false
        }
    }

    internal suspend fun syncOnlyIfVersionChanged(
        currentVersion: Int,
        readVersion: () -> Int,
        sync: suspend () -> Unit,
        persistVersion: (Int) -> Boolean
    ): Boolean = versionResyncMutex.withLock {
        if (readVersion() == currentVersion) return@withLock false
        sync()
        check(persistVersion(currentVersion)) { "Could not persist reminder schedule version" }
        true
    }

    private const val TAG = "ExamReminderScheduler"
    private const val SCHEDULE_STATE_PREFERENCES = "exam_reminder_schedule_state"
    private const val SCHEDULED_VERSION_KEY = "scheduled_app_version"

    fun scheduleSnoozeReminder(
        context: Context,
        examId: String,
        startsAtMillis: Long,
        delayMinutes: Long = 10L
    ) {
        val delay = delayMinutes.coerceIn(1L, 180L)
        val triggerAtMillis = System.currentTimeMillis() + delay * 60_000L
        if (triggerAtMillis >= startsAtMillis) return

        val inputData = Data.Builder()
            .putString(ExamReminderWorker.KEY_EXAM_ID, examId)
            .putLong(ExamReminderWorker.KEY_STARTS_AT, startsAtMillis)
            .putBoolean(ExamReminderWorker.KEY_SNOOZE, true)
            .putString(
                ExamReminderWorker.KEY_REMINDER_LABEL,
                context.resources.getQuantityString(R.plurals.reminder_snooze_minutes, delay.toInt(), delay)
            )
            .build()

        val request = OneTimeWorkRequestBuilder<ExamReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .setInputData(inputData)
            .build()

        val workManager = WorkManager.getInstance(context)
        workManager.enqueueUniqueWork(
            snoozeWorkName(examId),
            ExistingWorkPolicy.REPLACE,
            request
        )
        // A previous snooze may have finished by queuing a separate quiet-end
        // delivery. Replacing its original work does not cancel that delivery.
        workManager.cancelAllWorkByTag(quietSnoozeTag(examId))
    }

    private fun quietSnoozeTag(examId: String): String = "exam-reminder-quiet-snooze-tag-$examId"

    internal data class ReminderTrigger(
        val triggerAtMillis: Long,
        val leadMinutes: Long? = null
    )

    private fun deliverySlotName(
        examId: String,
        startsAtMillis: Long,
        triggerAtMillis: Long,
        snooze: Boolean
    ): String {
        // Ordinary requests and late automatic requests compete for the same
        // exam occurrence and instant. A deliberate snooze has its own slot.
        val kind = if (snooze) "snooze-slot" else "slot"
        return "exam-reminder-$kind-$examId-$startsAtMillis-$triggerAtMillis"
    }

    private fun workTag(examId: String): String = "exam-reminder-tag-$examId"

    internal fun resolveTriggerTimes(
        exam: Exam,
        quietHours: QuietHoursConfig,
        nowMillis: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault()
    ): List<ReminderTrigger> {
        val raw = mutableListOf<ReminderTrigger>()

        exam.reminderAtEpochMillis?.let { exactAt ->
            raw += ReminderTrigger(
                triggerAtMillis = exactAt
            )
        }

        val leadTimes = exam.normalizedReminderLeadTimes()

        leadTimes.forEach { minutes ->
            val triggerAt = exam.startsAtEpochMillis - minutes * 60_000L
            raw += ReminderTrigger(
                triggerAtMillis = triggerAt,
                leadMinutes = minutes
            )
        }

        return raw
            .mapNotNull { trigger ->
                val adjusted = adjustTriggerForQuietHours(
                    triggerAtMillis = trigger.triggerAtMillis,
                    examStartMillis = exam.startsAtEpochMillis,
                    enabled = quietHours.enabled,
                    startMinutesOfDay = quietHours.startMinutesOfDay,
                    endMinutesOfDay = quietHours.endMinutesOfDay,
                    zone = zone
                ) ?: return@mapNotNull null
                trigger.copy(triggerAtMillis = adjusted)
            }
            .filter { it.triggerAtMillis > nowMillis }
            .distinctBy { it.triggerAtMillis }
            .sortedBy { it.triggerAtMillis }
    }

    private fun formatLeadTimeLabel(context: Context, minutes: Long): String {
        val safe = minutes.coerceAtLeast(1L)
        val days = safe / (24L * 60L)
        val hours = (safe % (24L * 60L)) / 60L
        val mins = safe % 60L
        val parts = buildList {
            if (days > 0L) {
                val quantity = days.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                add(context.resources.getQuantityString(R.plurals.reminder_lead_days, quantity, days))
            }
            if (hours > 0L) add(context.getString(R.string.reminder_lead_hours, hours))
            if (mins > 0L) add(context.getString(R.string.reminder_lead_minutes, mins))
        }
        return context.getString(R.string.reminder_lead_time, parts.joinToString(" "))
    }
}

@Serializable
private data class ReminderScheduleEntry(
    val id: String,
    val startsAt: Long,
    val customReminder: Long?,
    val leadTimes: List<Long>
)

internal fun reminderScheduleFingerprint(
    exams: List<Exam>,
    quietHours: QuietHoursConfig,
    zone: ZoneId
): String {
    val entries = exams.sortedBy { it.id }.map { exam ->
        ReminderScheduleEntry(
            exam.id,
            exam.startsAtEpochMillis,
            exam.reminderAtEpochMillis,
            exam.normalizedReminderLeadTimes()
        )
    }
    val config = "${BuildConfig.VERSION_CODE}|${zone.id}|${quietHours.enabled}|" +
        "${quietHours.startMinutesOfDay}|${quietHours.endMinutesOfDay}|${Json.encodeToString(entries)}"
    return MessageDigest.getInstance("SHA-256").digest(config.toByteArray()).toHexFingerprint()
}

private fun ByteArray.toHexFingerprint(): String = joinToString("") { it.toUByte().toString(16).padStart(2, '0') }
