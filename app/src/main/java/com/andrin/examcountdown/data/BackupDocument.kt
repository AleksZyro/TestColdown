package com.andrin.examcountdown.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

private enum class BackupCollection(val key: String, val label: String, val limit: Int) {
    EXAMS("exams", "Prüfungen", 5_000),
    LESSONS("lessons", "Lektionen", 15_000),
    EVENTS("events", "Termine", 8_000),
    CHANGES("timetableChanges", "Stundenplanänderungen", 500)
}

private fun requireBackupCollectionLimits(count: (BackupCollection) -> Int) {
    for (collection in BackupCollection.entries) {
        require(count(collection) <= collection.limit) {
            "Die Sicherung enthält zu viele ${collection.label} (max. ${collection.limit})."
        }
    }
}

internal fun encodeBackupDocument(json: Json, backup: AppBackup): String {
    requireBackupCollectionLimits {
        when (it) {
            BackupCollection.EXAMS -> backup.exams.size
            BackupCollection.LESSONS -> backup.lessons.size
            BackupCollection.EVENTS -> backup.events.size
            BackupCollection.CHANGES -> backup.timetableChanges.size
        }
    }
    val encoded = json.encodeToString(backup)
    require(encoded.length <= MAX_DECODED_BACKUP_CHARS) {
        "Die Sicherung ist zu gross und könnte nicht wiederhergestellt werden."
    }
    return encoded
}

internal fun decodeBackupDocument(json: Json, raw: String): AppBackup {
    val document = runCatching { json.parseToJsonElement(raw) as? JsonObject }
        .getOrElse { throw IllegalArgumentException("Backup-Datei ist ungültig.", it) }
        ?: throw IllegalArgumentException("Backup-Datei ist ungültig.")

    val version = document["schemaVersion"]?.let {
        val value = (it as? JsonPrimitive)?.takeUnless { primitive -> primitive.isString }?.intOrNull
        require(value != null) { "Backup-Datei ist ungültig." }
        require(value in 1..AppBackup.CURRENT_SCHEMA_VERSION) { "Nicht unterstützte Backup-Version ($value)." }
        value
    }
    val timestamp = document["exportedAtEpochMillis"]?.let {
        val value = (it as? JsonPrimitive)?.takeUnless { primitive -> primitive.isString }?.longOrNull
        require(value != null && value > 0) { "Backup-Datei ist ungültig." }
        value
    }
    val collections = BackupCollection.entries.associateWith { document[it.key] as? JsonArray }
    requireBackupCollectionLimits { collections[it]?.size ?: 0 }
    val usableCollections = collections.values.filterNotNull()
    // Older exports omitted default fields. Preserve identifiable legacy data,
    // but a bare object (or a version number alone) cannot restore a snapshot.
    require(timestamp != null || usableCollections.any { it.isNotEmpty() } ||
        (version != null && usableCollections.isNotEmpty())) {
        "Datei enthält keine erkennbaren TestColdown-Sicherungsdaten."
    }
    return runCatching { json.decodeFromJsonElement<AppBackup>(document) }
        .getOrElse { throw IllegalArgumentException("Backup-Datei ist ungültig.", it) }
}

/** A validated snapshot ready to show and apply. No stored data is accessed here. */
internal class PreparedBackupRestore internal constructor(val source: AppBackup) {
    val exams = source.exams.distinctBy { it.id }.sortedBy { it.startsAtEpochMillis }
    val lessons = source.lessons.distinctBy { it.id }.sortedBy { it.startsAtEpochMillis }
    val events = source.events.distinctBy { it.id }.sortedBy { it.startsAtEpochMillis }
    val changes = source.timetableChanges.sortedByDescending { it.changedAtEpochMillis }.distinctBy { entry ->
        "${entry.lessonId}|${entry.changeType}|${entry.startsAtEpochMillis}|${entry.oldValue.orEmpty()}|${entry.newValue.orEmpty()}|${entry.changedAtEpochMillis}"
    }
}

internal fun prepareBackupDocument(json: Json, raw: String): PreparedBackupRestore {
    val normalized = raw.trim()
    require(normalized.isNotBlank()) { "Backup ist leer." }
    require(normalized.length <= MAX_DECODED_BACKUP_CHARS) {
        "Die entschlüsselte Sicherung ist zu gross (max. $MAX_DECODED_BACKUP_CHARS Zeichen)."
    }
    return PreparedBackupRestore(decodeBackupDocument(json, normalized))
}
