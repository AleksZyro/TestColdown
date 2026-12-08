package com.andrin.examcountdown.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZonedDateTime

/** Manual school schedules use the same clock as their displayed dates. */
internal fun schoolPickerTime(epochMillis: Long): ZonedDateTime =
    Instant.ofEpochMilli(epochMillis).atZone(SchoolTime.schoolZone)

internal fun agendaStartOnDate(epochMillis: Long, year: Int, month: Int, day: Int): Long? {
    val previous = schoolPickerTime(epochMillis)
    return resolveSchoolPickerWallTime(previous, LocalDateTime.of(LocalDate.of(year, month, day), previous.toLocalTime()))
}

internal fun agendaStartAtTime(epochMillis: Long, hour: Int, minute: Int): Long? {
    val previous = schoolPickerTime(epochMillis)
    return resolveSchoolPickerWallTime(previous, LocalDateTime.of(previous.toLocalDate(), LocalTime.of(hour, minute)))
}

internal fun resolveSchoolPickerWallTime(previous: ZonedDateTime, target: LocalDateTime): Long? {
    val zone = SchoolTime.schoolZone
    // Do not let Java silently move a non-existent spring-forward time.
    if (zone.rules.getValidOffsets(target).isEmpty()) return null
    // On an autumn overlap, keep the previous offset if it still applies.
    return ZonedDateTime.ofLocal(target, zone, previous.offset).toInstant().toEpochMilli()
}
