package com.andrin.examcountdown.data

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

private val backupCollectionKeys = setOf("exams", "lessons", "events", "timetableChanges")

internal fun encodeBackupDocument(json: Json, backup: AppBackup): String {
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
    val collections = backupCollectionKeys.mapNotNull { document[it] as? JsonArray }
    // Older exports omitted default fields. Preserve identifiable legacy data,
    // but a bare object (or a version number alone) cannot restore a snapshot.
    require(timestamp != null || collections.any { it.isNotEmpty() } ||
        (version != null && collections.isNotEmpty())) {
        "Datei enthält keine erkennbaren TestColdown-Sicherungsdaten."
    }
    return runCatching { json.decodeFromJsonElement<AppBackup>(document) }
        .getOrElse { throw IllegalArgumentException("Backup-Datei ist ungültig.", it) }
}
