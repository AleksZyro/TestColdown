package com.andrin.examcountdown.data

import java.io.StringReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupInputTest {
    @Test fun acceptsExactlyTheLimitAndPreservesUnicode() {
        val input = "ä中🙂"
        assertEquals(input, readBackupDocument(StringReader(input), input.length))
    }

    @Test fun stopsAtTheFirstCharacterPastTheLimit() {
        val reader = StringReader("0123456789")
        assertThrows(IllegalArgumentException::class.java) { readBackupDocument(reader, 4) }
        // It read only the allowed prefix and one lookahead character.
        assertEquals('5'.code, reader.read())
    }

    @Test fun emptyFileCanBeHandledByTheDocumentValidator() {
        assertEquals("", readBackupDocument(StringReader(""), 1))
    }

    @Test fun worstCaseUtf8EncryptionOfAMaximumLengthBackupFits() {
        val input = "ࠀ".repeat(MAX_DECODED_BACKUP_CHARS)
        val encrypted = BackupCrypto.encrypt(input, "synthetic-test-password")
        assertEquals(encrypted, readBackupDocument(StringReader(encrypted)))
        assertEquals(input, BackupCrypto.decrypt(encrypted, "synthetic-test-password"))
    }
}
