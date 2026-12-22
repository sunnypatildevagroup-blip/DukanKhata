package com.dukaankhata.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Fmt {
    fun dateTime(ms: Long): String =
        DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

    fun date(ms: Long): String =
        DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault()).format(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()))

    fun day(d: LocalDate): String = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.getDefault()).format(d)
    fun month(m: YearMonth): String = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()).format(m)
}
