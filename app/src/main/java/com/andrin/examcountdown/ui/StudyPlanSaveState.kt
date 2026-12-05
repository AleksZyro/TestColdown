package com.andrin.examcountdown.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.andrin.examcountdown.model.SchoolEvent

/** State for one dialog and its asynchronous write. Runs on the UI thread. */
internal class StudyPlanSaveState {
    var saving by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set

    fun save(
        sessions: List<SchoolEvent>,
        persist: (List<SchoolEvent>, (Boolean) -> Unit) -> Unit,
        onSaved: () -> Unit
    ) {
        if (saving) return
        failed = false
        saving = true
        persist(sessions) { saved ->
            saving = false
            failed = !saved
            if (saved) onSaved()
        }
    }
}

@Composable
internal fun StudyPlanSaveButton(saving: Boolean, onClick: () -> Unit) {
    TextButton(enabled = !saving, onClick = onClick) {
        Text(if (saving) "Wird gespeichert …" else "Erstellen")
    }
}

@Composable
internal fun StudyPlanSaveError(failed: Boolean) {
    if (failed) {
        Text(
            text = "Lern-Sessions nicht gespeichert. Versuche es erneut.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
    }
}
