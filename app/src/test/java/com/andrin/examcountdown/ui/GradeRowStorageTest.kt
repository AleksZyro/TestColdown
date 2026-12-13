package com.andrin.examcountdown.ui

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class GradeRowStorageTest {
    @Test
    fun savedGradeRowsReloadWithTheirValuesAndAnUnusedNextId() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val preferences = app.getSharedPreferences("synthetic-grades", Context.MODE_PRIVATE)
        assertNull(GradeRowStorage(preferences).load())
        val rows = (1..3).map { GradeRow(it, "5,25", "2", "Mathematik") }

        GradeRowStorage(preferences).save(rows)
        val restored = checkNotNull(GradeRowStorage(preferences).load())
        val nextId = nextGradeRowId(restored)

        assertEquals(rows, restored)
        assertFalse(restored.any { it.id == nextId })
        assertEquals(4, nextId)
    }

    @Test
    fun restoredRowsCanBeAddedAndDeletedWithoutRemovingTheRestoredRow() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val preferences = app.getSharedPreferences("restored-grade-rows", Context.MODE_PRIVATE)
        preferences.edit().clear().commit()
        val firstStorage = GradeRowStorage(preferences)
        firstStorage.save(listOf(GradeRow(3, "", "1", "Allgemein")))

        val restored = checkNotNull(GradeRowStorage(preferences).load())
        val newRow = GradeRow(nextGradeRowId(restored), "", "1", "Allgemein")
        firstStorage.save(restored + newRow)
        val afterRestart = checkNotNull(GradeRowStorage(preferences).load())
        firstStorage.save(afterRestart.filterNot { it.id == newRow.id })

        assertEquals(4, newRow.id)
        assertEquals(listOf(3), GradeRowStorage(preferences).load()?.map { it.id })
        preferences.edit().clear().commit()
    }
}
