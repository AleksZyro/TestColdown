package com.andrin.examcountdown.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {
    @Test
    fun encrypt_then_decrypt_roundtrip() {
        val raw = """{"schemaVersion":10,"exams":[]}"""
        val password = "StrongPass123"

        val encrypted = BackupCrypto.encrypt(raw, password)

        assertTrue(BackupCrypto.isEncryptedPayload(encrypted))
        assertNotEquals(raw, encrypted)
        assertEquals(raw, BackupCrypto.decrypt(encrypted, password))
    }

    @Test
    fun importsOriginalBackupFormatWithLegacyPasswordTrimming() {
        val originalBackup = "ECBKP1:AAECAwQFBgcICQoLDA0ODw.EBESExQVFhcYGRob.jn18yY2zlH1dVvkECGDr2PKjm2dtihQSRy+Xj/5QERYVEIxnPXVU"

        assertTrue(BackupCrypto.isEncryptedPayload(originalBackup))
        assertEquals("legacy synthetic backup", BackupCrypto.decrypt(originalBackup, "  LegacyPass123  "))
    }

    @Test
    fun newBackupPersistsIterationsAndPreservesPasswordWhitespace() {
        val password = "  StrongPass123  "
        val backup = BackupCrypto.encrypt("synthetic backup", password)

        assertTrue(backup.startsWith("ECBKP2:600000."))
        assertEquals("synthetic backup", BackupCrypto.decrypt(backup, password))
    }

    @Test(expected = IllegalArgumentException::class)
    fun newBackupRejectsPasswordWithoutItsOriginalWhitespace() {
        val backup = BackupCrypto.encrypt("synthetic backup", "  StrongPass123  ")
        BackupCrypto.decrypt(backup, "StrongPass123")
    }

    @Test(expected = IllegalArgumentException::class)
    fun decryptRejectsIterationsOutsideTheSupportedRange() {
        val backup = BackupCrypto.encrypt("synthetic backup", "StrongPass123")
        BackupCrypto.decrypt(backup.replace("ECBKP2:600000.", "ECBKP2:2000001."), "StrongPass123")
    }

    @Test(expected = IllegalArgumentException::class)
    fun decrypt_with_wrong_password_throws() {
        val raw = """{"schemaVersion":10,"exams":[]}"""
        val encrypted = BackupCrypto.encrypt(raw, "CorrectPass")
        BackupCrypto.decrypt(encrypted, "WrongPass")
    }

    @Test(expected = IllegalArgumentException::class)
    fun encrypt_with_short_password_throws() {
        val raw = """{"schemaVersion":10,"exams":[]}"""
        BackupCrypto.encrypt(raw, "short")
    }
}
