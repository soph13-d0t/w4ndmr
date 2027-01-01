package com.w4ndmr.app.downloader

import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/** Wall-clock helpers for the "start download later" presets. */
object ScheduleTimes {

    fun inMinutes(now: Long, minutes: Int): Long = now + TimeUnit.MINUTES.toMillis(minutes.toLong())

    /** Next daily repeat slot strictly after [now]. */
    fun nextRepeat(startAt: Long, now: Long): Long {
        val day = TimeUnit.DAYS.toMillis(1)
        var next = startAt + day
        while (next <= now) next += day
        return next
    }

    /**
     * Next occurrence of [hour]:00 local time. With [tomorrow] the result is always at least
     * one day out, which is what "tomorrow 2 AM" means.
     */
    fun nextDailyAt(
        hour: Int,
        now: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        tomorrow: Boolean = false
    ): Long {
        val current = ZonedDateTime.ofInstant(Instant.ofEpochMilli(now), zone)
        var target = current.withHour(hour).withMinute(0).withSecond(0).withNano(0)
        if (tomorrow) {
            target = target.plusDays(1)
        } else if (!target.isAfter(current)) {
            target = target.plusDays(1)
        }
        return target.toInstant().toEpochMilli()
    }
}
