package com.instabot.app

import com.instabot.app.domain.TimezoneManager
import org.junit.Assert.*
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class TimezoneManagerTest {

    @Test
    fun testDefaultTimezoneIsAsiaKolkata() {
        val zone = TimezoneManager.getDeclaredZoneId()
        assertEquals(ZoneId.of("Asia/Kolkata"), zone)
    }

    @Test
    fun testCurrentRewardDateCalculation() {
        // Fix instant to known epoch: 2026-10-11T12:00:00Z -> In Asia/Kolkata (+5:30) is 2026-10-11
        val instant = Instant.parse("2026-10-11T12:00:00Z")
        val dateStr = TimezoneManager.getCurrentRewardDate(instant.toEpochMilli())
        assertEquals("2026-10-11", dateStr)
    }

    @Test
    fun testMidnightBoundaryCrossedDetection() {
        // Day change detected
        assertTrue(TimezoneManager.hasDayChanged("2026-10-10", Instant.parse("2026-10-11T05:00:00Z").toEpochMilli()))
        // Same day
        assertFalse(TimezoneManager.hasDayChanged("2026-10-11", Instant.parse("2026-10-11T05:00:00Z").toEpochMilli()))
    }

    @Test
    fun testNextRewardDateIsTomorrow() {
        val instant = Instant.parse("2026-10-11T12:00:00Z")
        val nextDate = TimezoneManager.getNextRewardDate(instant.toEpochMilli())
        assertEquals("2026-10-12", nextDate)
    }
}
