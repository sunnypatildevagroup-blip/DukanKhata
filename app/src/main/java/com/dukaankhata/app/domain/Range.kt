package com.dukaankhata.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class RangeChoice { ALL, THIS_MONTH, LAST_30, CUSTOM }

object RangeResolver {
    /** Returns (from, to) in epoch millis. ALL means no limits. */
    fun resolve(choice: RangeChoice, customFrom: Long, customTo: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Pair<Long, Long> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when (choice) {
            RangeChoice.ALL -> 0L to Long.MAX_VALUE
            RangeChoice.THIS_MONTH -> Reports.dayStart(today.withDayOfMonth(1), zone) to Reports.dayEnd(today, zone)
            RangeChoice.LAST_30 -> Reports.dayStart(today.minusDays(29), zone) to Reports.dayEnd(today, zone)
            RangeChoice.CUSTOM -> {
                val a = Instant.ofEpochMilli(minOf(customFrom, customTo)).atZone(zone).toLocalDate()
                val b = Instant.ofEpochMilli(maxOf(customFrom, customTo)).atZone(zone).toLocalDate()
                Reports.dayStart(a, zone) to Reports.dayEnd(b, zone)
            }
        }
    }

    fun startOfToday(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Reports.dayStart(LocalDate.ofInstant(Instant.ofEpochMilli(now), zone), zone)
}
