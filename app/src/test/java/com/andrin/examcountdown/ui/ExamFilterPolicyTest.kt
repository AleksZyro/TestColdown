package com.andrin.examcountdown.ui

import com.andrin.examcountdown.model.Exam
import com.andrin.examcountdown.ui.tabs.*
import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime
import java.util.TimeZone

class ExamFilterPolicyTest {
    private val now = 1_000_000L
    private val near = Exam(id = "near", title = "Zoologie", subject = "Biologie", startsAtEpochMillis = now + 100)
    private val far = Exam(id = "far", title = "Algebra", subject = "Mathematik", location = "Raum 42",
        startsAtEpochMillis = now + 10 * 86_400_000L)
    private val past = Exam(id = "past", title = "Vergangen", startsAtEpochMillis = now - 1)

    @Test fun spotlightIsEarliestUpcomingForEverySortOrder() {
        ExamSortMode.entries.forEach { sort ->
            val visible = filterExams(listOf(far, past, near), emptyMap(), ExamFilters(sort = sort), now)
            assertEquals(near, nextUpcomingExam(visible, now))
        }
    }

    @Test fun spotlightDistinguishesTheNextExamInAFilteredListFromTheOverallNextExam() {
        val exams = listOf(far, past, near)
        val overall = nextUpcomingExam(exams, now)
        val filtered = filterExams(exams, emptyMap(), ExamFilters(subject = "Mathematik"), now)
        assertEquals(far, nextUpcomingExam(filtered, now))
        assertEquals("Nächste Prüfung im Filter", examSpotlightHeading(filtered.single(), overall))
        assertEquals("Nächste Prüfung", examSpotlightHeading(near, overall))
    }

    @Test fun sortingAloneDoesNotChangeTheOverallSpotlightHeading() {
        val exams = listOf(far, near)
        val overall = nextUpcomingExam(exams, now)
        val sorted = filterExams(exams, emptyMap(), ExamFilters(sort = ExamSortMode.TITLE_AZ), now)
        assertEquals(far, sorted.first())
        assertEquals("Nächste Prüfung", examSpotlightHeading(nextUpcomingExam(sorted, now)!!, overall))
    }

    @Test fun schoolTimeWindowDoesNotChangeWhenThePhoneUsesUtc() {
        val original = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        try {
            for ((start, lastMoment) in listOf(
                "2026-03-24T12:00:00+01:00" to "2026-03-31T12:00:00+02:00",
                "2026-10-20T12:00:00+02:00" to "2026-10-27T12:00:00+01:00"
            )) {
                val now = ZonedDateTime.parse(start).toInstant().toEpochMilli()
                val boundary = ZonedDateTime.parse(lastMoment).toInstant().toEpochMilli()
                val inside = near.copy(startsAtEpochMillis = boundary)
                val outside = far.copy(startsAtEpochMillis = boundary + 1)
                assertEquals(start, listOf(inside), filterExams(listOf(inside, outside), emptyMap(),
                    ExamFilters(window = ExamWindowFilter.NEXT_7), now))
            }
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test fun pastExamsAreNeverLabelledAsNext() {
        assertNull(nextUpcomingExam(listOf(past), now))
        assertEquals(near, nextUpcomingExam(listOf(near), near.startsAtEpochMillis))
        assertNull(nextUpcomingExam(listOf(near), near.startsAtEpochMillis + 1))
    }

    @Test fun resetRemovesEveryFilterAndRestoresChronologicalOrder() {
        val restricted = ExamFilters(query = "fehlt", subject = "Biologie", window = ExamWindowFilter.NEXT_7,
            sort = ExamSortMode.LATEST_FIRST)
        assertTrue(filterExams(listOf(near, far), emptyMap(), restricted, now).isEmpty())
        assertEquals(listOf(near, far), filterExams(listOf(far, near), emptyMap(), ExamFilters(), now))
    }

    @Test fun timeWindowIsInclusiveAndRecomputedWhenTimePasses() {
        val edge = near.copy(startsAtEpochMillis = now + 7 * 86_400_000L)
        val filters = ExamFilters(window = ExamWindowFilter.NEXT_7)
        assertEquals(listOf(near, edge), filterExams(listOf(past, edge, near, far), emptyMap(), filters, now))
        assertEquals(listOf(edge), filterExams(listOf(near, edge), emptyMap(), filters, now + 101))
    }

    @Test fun sevenDaysKeepsTheSameLocalTimeAcrossSpringClockChange() {
        assertLocalSevenDayWindow("2027-03-23T09:00:00+01:00[Europe/Zurich]")
    }

    @Test fun sevenDaysKeepsTheSameLocalTimeAcrossAutumnClockChange() {
        assertLocalSevenDayWindow("2027-10-26T09:00:00+02:00[Europe/Zurich]")
    }

    private fun assertLocalSevenDayWindow(start: String) {
        val localNow = ZonedDateTime.parse(start)
        val nowMillis = localNow.toInstant().toEpochMilli()
        val localCutoff = localNow.plusDays(7).toInstant().toEpochMilli()
        val atCutoff = near.copy(id = "cutoff", startsAtEpochMillis = localCutoff)
        val afterCutoff = far.copy(id = "after", startsAtEpochMillis = localCutoff + 30 * 60_000L)
        val filters = ExamFilters(window = ExamWindowFilter.NEXT_7)

        assertEquals(
            listOf(atCutoff),
            filterExams(listOf(afterCutoff, atCutoff), emptyMap(), filters, nowMillis, localNow.zone)
        )
    }

    @Test fun searchUsesPresentedTitleSubjectAndLocation() {
        val details = mapOf(near.id to ExamSearchDetails("Zellteilung", "Naturkunde"))
        assertEquals(listOf(near), filterExams(listOf(near, far), details,
            ExamFilters(query = "  ZELLTEILUNG ", subject = "Naturkunde"), now))
        assertEquals(listOf(far), filterExams(listOf(near, far), details, ExamFilters(query = "raum 42"), now))
    }

    @Test fun searchFindsAllTermsAcrossFieldsRegardlessOfOrderOrWhitespace() {
        val details = mapOf(far.id to ExamSearchDetails("Lineare Algebra", "Mathematik"))
        val exams = listOf(near, far)
        for (query in listOf("42    MATHE  linear", "linear Mathe\u00a042", "Mathe 42 linear")) {
            assertEquals(listOf(far), filterExams(exams, details, ExamFilters(query = query), now))
        }
        assertTrue(filterExams(exams, details, ExamFilters(query = "Mathe 42 Zoologie"), now).isEmpty())
    }

    @Test fun searchIgnoresAccentsWithoutChangingTheSelectedSubject() {
        val french = near.copy(title = "Les réseaux sociaux", subject = "Französisch", location = "Bâtiment A")
        val filters = ExamFilters(query = "reseaux batiment", subject = "Französisch")
        assertEquals(listOf(french), filterExams(listOf(french, far), emptyMap(), filters, now))
        val otherSubject = filters.copy(subject = "Mathematik")
        assertTrue(filterExams(listOf(french, far), emptyMap(), otherSubject, now).isEmpty())
    }
}
