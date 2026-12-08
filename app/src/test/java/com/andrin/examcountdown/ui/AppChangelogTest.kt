package com.andrin.examcountdown.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppChangelogTest {
    @Test
    fun publishedProductionVersionsHaveSpecificNotes() {
        assertTrue(changelogEntriesFor("v1.6.13").any { it.contains("Schrift") && it.contains("schmalen Displays") })
        assertTrue(changelogEntriesFor(" 1.6.14+review ").any { it.contains("Suche und Filter") })
    }

    @Test
    fun knownBetaHasItsOwnNotesWithoutClaimingAnUnpublishedProductionRelease() {
        assertTrue(changelogEntriesFor("1.6.15-beta.15").any { it.contains("Optionen") })
        assertFalse(changelogEntriesFor("1.6.15").any { it.contains("Optionen") })
        assertFalse(changelogEntriesFor("1.6.15-beta.14").any { it.contains("Optionen") })
    }

    @Test
    fun onlyTheMatchingPreviewHistoryIncludesTheBetaEntry() {
        val preview = changelogTimeline(" v1.6.15-beta.15+review ")
        assertEquals("1.6.15-beta.15", preview.first().versionName)
        assertEquals(changelogTimeline(), preview.drop(1))
        assertEquals(changelogTimeline(), changelogTimeline("1.6.15-beta.14"))
        assertEquals(changelogTimeline(), changelogTimeline("1.6.15"))
    }

    @Test
    fun productionHistoryStartsWithTheLastPublishedVersions() {
        assertEquals(listOf("1.6.14", "1.6.13", "1.6.12"), changelogTimeline().take(3).map { it.versionName })
        assertFalse(changelogTimeline().any { it.versionName.contains("beta") || it.versionName == "1.6.15" })
    }
}
