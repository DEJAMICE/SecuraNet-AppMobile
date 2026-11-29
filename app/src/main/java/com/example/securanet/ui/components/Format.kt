package com.example.securanet.ui.components

import com.example.securanet.data.remote.dto.parseApiInstant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val apiDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.getDefault())

/** "2026-11-24T22:51:00Z" → "24 nov 2026 · 17:51" in the device time zone. */
fun formatApiDate(raw: String): String =
    parseApiInstant(raw)?.atZone(ZoneId.systemDefault())?.format(apiDateFormatter) ?: raw
