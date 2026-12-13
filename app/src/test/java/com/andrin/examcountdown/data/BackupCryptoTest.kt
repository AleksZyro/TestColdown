package com.andrin.examcountdown.data

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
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
    fun legacy_backup_is_detected_and_uses_the_trimmed_password() {
        val plainText = "legacy backup contents"
        val legacy = legacyPayload(plainText, "StrongPass123")

        assertTrue(BackupCrypto.isEncryptedPayload(legacy))
        assertEquals(plainText, BackupCrypto.decrypt(legacy, "  StrongPass123  "))
    }

    @Test
    fun version_two_roundtrip_preserves_password_whitespace() {
        val plainText = "new backup contents"
        val password = "  StrongPass123  "
        val encrypted = BackupCrypto.encrypt(plainText, password)

        assertEquals(plainText, BackupCrypto.decrypt(encrypted, password))
    }

    @Test(expected = IllegalArgumentException::class)
    fun version_two_does_not_trim_the_password() {
        val encrypted = BackupCrypto.encrypt("new backup contents", "  StrongPass123  ")
        BackupCrypto.decrypt(encrypted, "StrongPass123")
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

    private fun legacyPayload(plainText: String, password: String): String {
        val salt = ByteArray(16) { it.toByte() }
        val iv = ByteArray(12) { (it + 16).toByte() }
        val spec = PBEKeySpec(password.trim().toCharArray(), salt, 120_000, 256)
        val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
        spec.clearPassword()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val encoder = Base64.getEncoder().withoutPadding()
        return "ECBKP1:${listOf(salt, iv, encrypted).joinToString(".") { encoder.encodeToString(it) }}"
    }
}
