package com.andrin.examcountdown.data

import java.io.Reader

internal const val MAX_DECODED_BACKUP_CHARS = 1_000_000

// UTF-8 uses at most three bytes per UTF-16 code unit. Base64 adds one third;
// the extra room covers the encrypted format's prefix, salt, IV and tag.
internal const val MAX_BACKUP_DOCUMENT_CHARS = 4 * MAX_DECODED_BACKUP_CHARS + 1_024

internal fun readBackupDocument(reader: Reader, limit: Int = MAX_BACKUP_DOCUMENT_CHARS): String {
    require(limit in 1..MAX_BACKUP_DOCUMENT_CHARS)
    val content = StringBuilder(minOf(limit, 8_192))
    val buffer = CharArray(8_192)
    while (true) {
        val remaining = limit - content.length
        val count = reader.read(buffer, 0, minOf(buffer.size, remaining + 1))
        if (count < 0) return content.toString()
        require(count <= remaining) { "Die ausgewählte Sicherungsdatei ist zu gross." }
        content.append(buffer, 0, count)
    }
}
