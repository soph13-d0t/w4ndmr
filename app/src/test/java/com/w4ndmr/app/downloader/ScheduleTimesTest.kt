package com.w4ndmr.app.downloader

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class ScheduleTimesTest {

    private val utc = ZoneId.of("UTC")

    private fun instant(text: String): Long =
        ZonedDateTime.parse(text).toInstant().toEpochMilli()

    @Test
    fun `inMinutes adds the requested delay`() {
        assertEquals(TimeUnit.MINUTES.toMillis(15), ScheduleTimes.inMinutes(0, 15))
    }

    @Test
    fun `nextDailyAt picks today when the hour is still ahead`() {
        val now = instant("2027-01-01T00:30:00Z")
        val next = ScheduleTimes.nextDailyAt(2, now, utc)
        assertEquals(instant("2027-01-01T02:00:00Z"), next)
    }

    @Test
    fun `nextDailyAt rolls to tomorrow when the hour passed`() {
        val now = instant("2027-01-01T03:30:00Z")
        val next = ScheduleTimes.nextDailyAt(2, now, utc)
        assertEquals(instant("2027-01-02T02:00:00Z"), next)
    }

    @Test
    fun `nextDailyAt with tomorrow always skips a day`() {
        val now = instant("2027-01-01T00:30:00Z")
        val next = ScheduleTimes.nextDailyAt(2, now, utc, tomorrow = true)
        assertEquals(instant("2027-01-02T02:00:00Z"), next)
    }

    @Test
    fun `nextRepeat moves a day ahead of now`() {
        val startAt = instant("2027-01-01T02:00:00Z")
        val now = instant("2027-01-04T05:00:00Z")
        assertEquals(instant("2027-01-05T02:00:00Z"), ScheduleTimes.nextRepeat(startAt, now))
    }

    @Test
    fun `nextRepeat uses the next slot when the start is still ahead`() {
        val startAt = instant("2027-01-01T02:00:00Z")
        val now = instant("2027-01-01T00:10:00Z")
        assertEquals(instant("2027-01-02T02:00:00Z"), ScheduleTimes.nextRepeat(startAt, now))
    }

    @Test
    fun `nextDailyAt keeps minutes and seconds at zero`() {
        val now = instant("2027-03-04T23:59:59Z")
        val next = Instant.ofEpochMilli(ScheduleTimes.nextDailyAt(2, now, utc))
            .atZone(utc)
        assertEquals(2, next.hour)
        assertEquals(0, next.minute)
        assertEquals(0, next.second)
    }
}
