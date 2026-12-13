package com.andrin.examcountdown.data

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.IOException
import java.security.GeneralSecurityException
import javax.crypto.AEADBadTagException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class SecureIcalUrlStore private constructor(
    openPrimary: () -> OpenedCalendarPreferences,
    openLegacy: () -> SharedPreferences?
) {
    private val primary by lazy(openPrimary)
    private val securePreferences get() = primary.preferences
    private val legacyPreferences by lazy(openLegacy)
    private val storageProblem = MutableStateFlow(false)
    internal val needsCalendarReconnect = storageProblem.asStateFlow()

    constructor(context: Context) : this(
        openPrimary = { openPrimaryPreferences(context.applicationContext) },
        openLegacy = {
            try {
                createEncryptedPreferences(context.applicationContext, LEGACY_PREFERENCES_NAME)
            } catch (error: Exception) {
                if (!isCalendarStorageFailure(error)) throw error
                null
            }
        }
    )

    @VisibleForTesting
    internal constructor(
        securePreferencesOverride: SharedPreferences,
        legacyPreferencesOverride: SharedPreferences? = null,
        @Suppress("UNUSED_PARAMETER")
        marker: TestConstructorMarker = TestConstructorMarker
    ) : this(
        openPrimary = { OpenedCalendarPreferences(securePreferencesOverride, recovered = false) },
        openLegacy = { legacyPreferencesOverride }
    )

    private fun migrateLegacyUrlsIfNeeded(): List<String> {
        val secureUrls = readUrlsFromPreferences(securePreferences)
        if (secureUrls.isNotEmpty()) {
            return secureUrls
        }

        val legacyUrls = readUrlsFromPreferences(legacyPreferences)
        if (legacyUrls.isEmpty()) {
            return emptyList()
        }

        persistUrls(legacyUrls)
        clearLegacyEntries()
        return legacyUrls
    }

    private fun readUrlsFromPreferences(preferences: SharedPreferences?): List<String> {
        if (preferences == null) return emptyList()

        val combined = preferences.getString(KEY_ICAL_URLS, null)
            ?.trim()
            .orEmpty()
        if (combined.isNotBlank()) {
            return combined
                .split('\n')
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(MAX_ICAL_URLS)
        }

        val legacySingle = preferences.getString(KEY_ICAL_URL_LEGACY, null)
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { listOf(it) }
            ?: emptyList()
        return legacySingle
            .distinct()
            .take(MAX_ICAL_URLS)
    }

    private fun persistUrls(urls: List<String>) {
        if (urls.isEmpty()) {
            securePreferences.edit()
                .remove(KEY_ICAL_URLS)
                .remove(KEY_ICAL_URL_LEGACY)
                .apply()
            return
        }

        securePreferences.edit()
            .remove(KEY_ICAL_URL_LEGACY)
            .putString(KEY_ICAL_URLS, urls.joinToString("\n"))
            .apply()
    }

    private fun clearLegacyEntries() {
        legacyPreferences?.edit()
            ?.remove(KEY_ICAL_URLS)
            ?.remove(KEY_ICAL_URL_LEGACY)
            ?.apply()
    }

    fun read(): String? = readAll().firstOrNull()

    fun readAll(): List<String> {
        return try {
            val urls = migrateLegacyUrlsIfNeeded()
            storageProblem.value = primary.recovered && urls.isEmpty()
            urls
        } catch (error: Exception) {
            if (!isCalendarStorageFailure(error)) throw error
            storageProblem.value = true
            emptyList()
        }
    }

    fun write(url: String?) {
        writeAll(url?.trim()?.takeIf { it.isNotBlank() }?.let { listOf(it) } ?: emptyList())
    }

    fun writeAll(urls: List<String>) {
        val normalized = urls
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(MAX_ICAL_URLS)

        try {
            persistUrls(normalized)
            clearLegacyEntries()
            storageProblem.value = false
        } catch (error: Exception) {
            if (!isCalendarStorageFailure(error)) throw error
            storageProblem.value = true
            throw IOException("Kalenderspeicher nicht verfügbar. Verbinde den Kalender erneut, sobald der Gerätespeicher entsperrt ist.", error)
        }
    }

    companion object {
        private const val PREFERENCES_NAME = "secure_exam_store"
        private const val LEGACY_PREFERENCES_NAME = "secure_exam_store_legacy"
        private const val KEY_ICAL_URLS = "secure_ical_urls"
        private const val KEY_ICAL_URL_LEGACY = "secure_ical_url"
        private const val MAX_ICAL_URLS = 2
        internal object TestConstructorMarker

        private fun masterKey(context: Context): MasterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        private fun openPrimaryPreferences(context: Context): OpenedCalendarPreferences {
            val key = masterKey(context)
            val recoveryState = context.getSharedPreferences("calendar_store_recovery_state", Context.MODE_PRIVATE)
            return openRecoverableCalendarPreferences(
                useRecovery = recoveryState.getBoolean("use_recovery", false),
                openOriginal = { createEncryptedPreferences(context, PREFERENCES_NAME, key) },
                openRecovery = { createEncryptedPreferences(context, "${PREFERENCES_NAME}_recovered", key) },
                persistRecovery = {
                    if (!recoveryState.edit().putBoolean("use_recovery", true).commit()) {
                        throw IOException("Kalender-Wiederherstellung konnte nicht gespeichert werden.")
                    }
                }
            )
        }

        private fun createEncryptedPreferences(
            context: Context,
            fileName: String,
            masterKey: MasterKey = masterKey(context)
        ): SharedPreferences {
            return EncryptedSharedPreferences.create(
                context,
                fileName,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }
    }
}

internal data class OpenedCalendarPreferences(
    val preferences: SharedPreferences,
    val recovered: Boolean
)

internal fun openRecoverableCalendarPreferences(
    useRecovery: Boolean,
    openOriginal: () -> SharedPreferences,
    openRecovery: () -> SharedPreferences,
    persistRecovery: () -> Unit
): OpenedCalendarPreferences {
    if (useRecovery) return OpenedCalendarPreferences(openRecovery(), recovered = true)
    return try {
        OpenedCalendarPreferences(openOriginal(), recovered = false)
    } catch (error: Exception) {
        if (generateSequence<Throwable>(error) { it.cause }.none { it is AEADBadTagException }) throw error
        val fresh = openRecovery()
        persistRecovery()
        OpenedCalendarPreferences(fresh, recovered = true)
    }
}

private fun isCalendarStorageFailure(error: Exception): Boolean =
    error is GeneralSecurityException || error is IOException || error is SecurityException
