/**
 * Auramusic Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.app.ui.screens.wrapped

import androidx.compose.ui.graphics.Color
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class WrappedKind {
    MONTHLY,
    CHRISTMAS,
    YEARLY
}

data class WrappedTheme(
    val primary: Color,
    val secondary: Color,
    val backgroundStart: Color,
    val backgroundEnd: Color,
    val buttonBackground: Color,
    val buttonText: Color
)

object WrappedConstants {
    // Get current year for display
    val currentYear: Int
        get() = LocalDate.now().year

    // Keep YEAR for backward compatibility with WrappedManager
    const val YEAR = 2025

    val kind: WrappedKind
        get() = kindFor()

    fun kindFor(date: LocalDate = LocalDate.now()): WrappedKind = when {
        date.monthValue == 12 && date.dayOfMonth == 25 -> WrappedKind.CHRISTMAS
        date.monthValue == 1 && date.dayOfMonth == 1 -> WrappedKind.YEARLY
        else -> WrappedKind.MONTHLY
    }

    // Date range covered by the stats, inclusive on both ends.
    fun rangeFor(kind: WrappedKind, date: LocalDate = LocalDate.now()): Pair<LocalDate, LocalDate> =
        when (kind) {
            WrappedKind.MONTHLY -> {
                val month = date.minusMonths(1)
                val start = month.withDayOfMonth(1)
                start to start.withDayOfMonth(start.lengthOfMonth())
            }
            // Christmas Wrapped covers the whole year up to Christmas Eve.
            WrappedKind.CHRISTMAS ->
                LocalDate.of(date.year, 1, 1) to LocalDate.of(date.year, 12, 24)
            WrappedKind.YEARLY -> {
                val year = date.year - 1
                LocalDate.of(year, 1, 1) to LocalDate.of(year, 12, 31)
            }
        }

    // The earlier period used by the comparison page.
    fun previousRangeFor(kind: WrappedKind, date: LocalDate = LocalDate.now()): Pair<LocalDate, LocalDate> =
        when (kind) {
            WrappedKind.MONTHLY -> {
                val month = date.minusMonths(2)
                val start = month.withDayOfMonth(1)
                start to start.withDayOfMonth(start.lengthOfMonth())
            }
            WrappedKind.CHRISTMAS ->
                LocalDate.of(date.year - 1, 1, 1) to LocalDate.of(date.year - 1, 12, 24)
            WrappedKind.YEARLY -> {
                val year = date.year - 2
                LocalDate.of(year, 1, 1) to LocalDate.of(year, 12, 31)
            }
        }

    fun labelFor(kind: WrappedKind, date: LocalDate = LocalDate.now()): String = when (kind) {
        WrappedKind.MONTHLY ->
            date.minusMonths(1).format(DateTimeFormatter.ofPattern("MMMM yyyy"))
        WrappedKind.CHRISTMAS -> "Christmas ${date.year}"
        WrappedKind.YEARLY -> "${date.year - 1}"
    }

    fun themeFor(kind: WrappedKind): WrappedTheme = when (kind) {
        WrappedKind.MONTHLY -> WrappedTheme(
            primary = Color.White,
            secondary = Color.White,
            backgroundStart = Color(0xFF000000),
            backgroundEnd = Color(0xFF1A1A2E),
            buttonBackground = Color.White,
            buttonText = Color.Black
        )
        WrappedKind.CHRISTMAS -> WrappedTheme(
            primary = Color(0xFFFFD54F),
            secondary = Color(0xFFEF5350),
            backgroundStart = Color(0xFF450A0A),
            backgroundEnd = Color(0xFF052E16),
            buttonBackground = Color(0xFFFFD54F),
            buttonText = Color(0xFF450A0A)
        )
        WrappedKind.YEARLY -> WrappedTheme(
            primary = Color(0xFFFFD54F),
            secondary = Color(0xFF4DD0E1),
            backgroundStart = Color(0xFF0B1026),
            backgroundEnd = Color(0xFF2D1B4E),
            buttonBackground = Color(0xFFFFD54F),
            buttonText = Color(0xFF0B1026)
        )
    }

    val theme: WrappedTheme
        get() = themeFor(kindFor())

    // Get previous month for wrapped data
    val previousMonth: LocalDate
        get() = LocalDate.now().minusMonths(1)

    // Format for display: "March 2026" (or "Christmas 2026" / "2025" on the special days)
    val displayMonthYear: String
        get() = labelFor(kindFor())

    // Format for short display: "Mar 2026"
    val shortDisplayMonthYear: String
        get() {
            val formatter = DateTimeFormatter.ofPattern("MMM yyyy")
            return previousMonth.format(formatter)
        }

    // Playlist name with AuraMusic branding
    val PLAYLIST_NAME: String
        get() = "AuraMusic $displayMonthYear"
}
