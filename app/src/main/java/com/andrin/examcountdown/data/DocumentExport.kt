package com.andrin.examcountdown.data

import java.io.IOException
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible

internal suspend fun writeDocumentText(open: () -> OutputStream?, text: String) =
    runInterruptible(Dispatchers.IO) {
        openDocumentOutput(open).bufferedWriter(Charsets.UTF_8).use { writer -> writer.write(text) }
    }

internal suspend fun writeDocumentData(open: () -> OutputStream?, write: (OutputStream) -> Unit) =
    runInterruptible(Dispatchers.IO) {
        openDocumentOutput(open).use(write)
    }

private fun openDocumentOutput(open: () -> OutputStream?): OutputStream =
    open() ?: throw IOException("Datei konnte nicht geschrieben werden.")
