package com.andrin.examcountdown.data

import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.model.SchoolEvent
import com.andrin.examcountdown.model.TimetableLesson
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupDocumentTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun previewUsesTheSameDistinctSortedEntriesAsRestore() {
        val later = Exam(id = "later", title = "Später", startsAtEpochMillis = 2_000L)
        val former = Exam(id = "earlier", title = "Früher", startsAtEpochMillis = 1_000L)
        val event = SchoolEvent(id = "event", title = "Test", startsAtEpochMillis = 3_000L, endsAtEpochMillis = 4_000L)
        val backup = AppBackup(
            exams = listOf(later, former, later.copy(title = "Duplikat")),
            events = listOf(event, event)
        )

        val prepared = prepareBackupDocument(json, encodeBackupDocument(json, backup))

        assertEquals(listOf(former, later), prepared.exams)
        assertEquals(listOf(event), prepared.events)
        assertTrue(prepared.lessons.isEmpty())
        assertTrue(prepared.changes.isEmpty())
        assertEquals(backup, prepared.source)
    }

    @Test fun previewRejectsMalformedInputButRecognizesAValidEmptyBackup() {
        assertThrows(IllegalArgumentException::class.java) { prepareBackupDocument(json, "{}") }
        val prepared = prepareBackupDocument(json, encodeBackupDocument(json, AppBackup()))
        assertEquals(0, prepared.exams.size + prepared.lessons.size + prepared.events.size + prepared.changes.size)
    }

    @Test fun unrelatedJsonAndVersionAloneAreNotRestorable() {
        for (raw in listOf("{}", """{"unrelated":"notes"}""", """{"schemaVersion":10}""", "[]")) {
            assertThrows(IllegalArgumentException::class.java) { decodeBackupDocument(json, raw) }
        }
    }

    @Test fun malformedKnownPayloadIsNotRestorable() {
        assertThrows(IllegalArgumentException::class.java) {
            decodeBackupDocument(json, """{"schemaVersion":10,"exams":{}}""")
        }
        assertThrows(IllegalArgumentException::class.java) {
            decodeBackupDocument(json, """{"exportedAtEpochMillis":-1,"exams":[]}""")
        }
    }

    @Test fun newEmptyExportsRetainTheirIdentityAndCanBeRestored() {
        val empty = AppBackup()
        val document = encodeBackupDocument(json, empty)
        assertTrue(json.parseToJsonElement(document).jsonObject.containsKey("schemaVersion"))
        assertTrue(json.parseToJsonElement(document).jsonObject.containsKey("exportedAtEpochMillis"))
        assertEquals(empty, decodeBackupDocument(json, document))
    }

    @Test fun legacyExportsWithOmittedDefaultsStillWork() {
        val minimal = decodeBackupDocument(json, """{"exams":[{"title":"Synthetisch","startsAtEpochMillis":1793000000000}]}""")
        assertEquals("Synthetisch", minimal.exams.single().title)
        assertTrue(decodeBackupDocument(json, """{"exportedAtEpochMillis":1792000000000}""").exams.isEmpty())
        assertTrue(decodeBackupDocument(json, """{"schemaVersion":1,"exams":[]}""").exams.isEmpty())
    }

    @Test fun exportRejectsADocumentThatWouldExceedTheRestoreLimit() {
        val start = 1792000000000L
        val lessons = List(8_500) { index ->
            TimetableLesson(
                id = "synthetic-lesson-$index",
                title = "Synthetischer Unterricht",
                startsAtEpochMillis = start + 45L * 60_000 * index,
                endsAtEpochMillis = start + 45L * 60_000 * (index + 1)
            )
        }
        val common = AppBackup(lessons = lessons.take(10))
        assertEquals(common, decodeBackupDocument(json, encodeBackupDocument(json, common)))
        val tooLarge = AppBackup(lessons = lessons)
        assertTrue(json.encodeToString(tooLarge).length > MAX_DECODED_BACKUP_CHARS)
        val error = assertThrows(IllegalArgumentException::class.java) { encodeBackupDocument(json, tooLarge) }
        assertTrue(error.message.orEmpty().contains("nicht wiederhergestellt"))
    }

    @Test fun recordLimitRejectsTheWholeDocumentInsteadOfLosingEntries() {
        val exams = List(5_001) { index ->
            Exam(id = "synthetic-$index", title = "Test", startsAtEpochMillis = 1793000000000L)
        }
        val atLimit = AppBackup(exams = exams.take(5_000))
        val valid = encodeBackupDocument(json, atLimit)
        assertEquals(5_000, decodeBackupDocument(json, valid).exams.size)

        val overLimit = AppBackup(exams = exams)
        val legacy = json.encodeToString(overLimit)
        assertTrue(legacy.length < MAX_DECODED_BACKUP_CHARS)
        val rejected = assertThrows(IllegalArgumentException::class.java) { decodeBackupDocument(json, legacy) }
        assertTrue(rejected.message.orEmpty().contains("Prüfungen"))
        assertThrows(IllegalArgumentException::class.java) { encodeBackupDocument(json, overLimit) }
    }

    @Test fun unknownVersionsAreNotRestorable() {
        val error = assertThrows(IllegalArgumentException::class.java) {
            decodeBackupDocument(json, """{"schemaVersion":999,"exams":[]}""")
        }
        assertTrue(error.message.orEmpty().contains("Nicht unterstützte Backup-Version"))
    }
}
