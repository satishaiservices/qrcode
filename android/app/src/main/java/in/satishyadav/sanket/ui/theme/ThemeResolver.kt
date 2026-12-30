package `in`.satishyadav.sanket.ui.theme

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Pure time-based theme resolver for Sanket.
 *
 * Auto mode schedule:
 * - Day:   06:00 (inclusive) – 18:00 (exclusive)
 * - Night: 18:00 (inclusive) – 06:00 (exclusive)
 */
object ThemeResolver {
    const val DAY_START_HOUR = 6
    const val NIGHT_START_HOUR = 18

    val DAY_START: LocalTime = LocalTime.of(DAY_START_HOUR, 0)
    val NIGHT_START: LocalTime = LocalTime.of(NIGHT_START_HOUR, 0)

    /** Returns true when the resolved appearance should use the Night (dark) palette. */
    fun isDarkTheme(
        themeMode: ThemeMode,
        localTime: LocalTime = LocalTime.now()
    ): Boolean = when (themeMode) {
        ThemeMode.DAY -> false
        ThemeMode.NIGHT -> true
        ThemeMode.AUTO -> isNightTime(localTime)
    }

    /** Returns true for 18:00:00..23:59:59.999 and 00:00:00..05:59:59.999. */
    fun isNightTime(localTime: LocalTime): Boolean =
        localTime.isBefore(DAY_START) || !localTime.isBefore(NIGHT_START)

    /**
     * Milliseconds until the next 06:00 or 18:00 local time boundary,
     * used to transition Auto mode seamlessly without polling.
     */
    fun millisUntilNextBoundary(
        now: ZonedDateTime = ZonedDateTime.now(ZoneId.systemDefault())
    ): Long {
        val localDate = now.toLocalDate()
        val localTime = now.toLocalTime()

        val nextBoundaryLocal: LocalDateTime = when {
            localTime.isBefore(DAY_START) -> LocalDateTime.of(localDate, DAY_START)
            localTime.isBefore(NIGHT_START) -> LocalDateTime.of(localDate, NIGHT_START)
            else -> LocalDateTime.of(localDate.plusDays(1), DAY_START)
        }

        val nextBoundary = nextBoundaryLocal.atZone(now.zone)
        return Duration.between(now, nextBoundary).toMillis().coerceAtLeast(1_000L)
    }
}
