package com.drtamphuc.aiteam.os

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Đọc hạn "YYYY-MM-DD[ HH:mm]". Thuần Java để kiểm thử được. */
object DueDates {
    private val short = DateTimeFormatter.ofPattern("dd/MM")

    fun date(due: String): LocalDate? = runCatching { LocalDate.parse(due.take(10)) }.getOrNull()

    fun daysLeft(due: String, today: LocalDate): Long? = date(due)?.let { ChronoUnit.DAYS.between(today, it) }

    fun label(due: String, today: LocalDate): String {
        val d = date(due) ?: return due
        return when (val n = ChronoUnit.DAYS.between(today, d)) {
            0L -> "Hôm nay"
            1L -> "Ngày mai"
            else -> if (n < 0) "Trễ ${-n} ngày" else "${d.format(short)} · còn $n ngày"
        }
    }
}
