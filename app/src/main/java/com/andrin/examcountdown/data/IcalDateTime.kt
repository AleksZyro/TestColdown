package com.andrin.examcountdown.data

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.util.Locale

// Reject impossible dates instead of silently moving them to another calendar day.
// Seconds remain optional for compatibility with existing exports.
private val strictIcalTime = DateTimeFormatterBuilder()
    .appendPattern("uuuuMMdd'T'HHmm")
    .optionalStart().appendPattern("ss").optionalEnd()
    .toFormatter(Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)

internal fun parseIcalTimedMillis(value: String, localZone: () -> ZoneId): Long? = runCatching {
    val utc = value.endsWith("Z")
    val dateTime = LocalDateTime.parse(if (utc) value.dropLast(1) else value, strictIcalTime)
    dateTime.atZone(if (utc) ZoneOffset.UTC else localZone()).toInstant().toEpochMilli()
}.getOrNull()
