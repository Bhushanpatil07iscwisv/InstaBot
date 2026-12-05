package com.instabot.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object TimezoneManager {

    const val DEFAULT_TIMEZONE_ID = "Asia/Kolkata"
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /**
     * Returns the active declared ZoneId (defaulting to Asia/Kolkata).
     */
    fun getDeclaredZoneId(customZone: String? = null): ZoneId {
        return try {
            ZoneId.of(customZone ?: DEFAULT_TIMEZONE_ID)
        } catch (e: Exception) {
            ZoneId.of(DEFAULT_TIMEZONE_ID)
        }
    }

    /**
     * Gets the current reward date in YYYY-MM-DD format for the declared timezone.
     */
    fun getCurrentRewardDate(nowMillis: Long = System.currentTimeMillis(), zoneId: ZoneId = getDeclaredZoneId()): String {
        val localDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        return localDate.format(dateFormatter)
    }

    /**
     * Gets the next reward date in YYYY-MM-DD format.
     */
    fun getNextRewardDate(nowMillis: Long = System.currentTimeMillis(), zoneId: ZoneId = getDeclaredZoneId()): String {
        val tomorrow = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate().plusDays(1)
        return tomorrow.format(dateFormatter)
    }

    /**
     * Checks if a recorded date has crossed into a new day (midnight boundary).
     */
    fun hasDayChanged(lastRecordedDate: String, nowMillis: Long = System.currentTimeMillis(), zoneId: ZoneId = getDeclaredZoneId()): Boolean {
        val currentDate = getCurrentRewardDate(nowMillis, zoneId)
        return currentDate != lastRecordedDate
    }

    /**
     * Calculates epoch millis until next local midnight.
     */
    fun getMillisUntilMidnight(nowMillis: Long = System.currentTimeMillis(), zoneId: ZoneId = getDeclaredZoneId()): Long {
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val midnightTomorrow = now.toLocalDate().plusDays(1).atStartOfDay(zoneId).toInstant()
        return (midnightTomorrow.toEpochMilli() - nowMillis).coerceAtLeast(0L)
    }
}
