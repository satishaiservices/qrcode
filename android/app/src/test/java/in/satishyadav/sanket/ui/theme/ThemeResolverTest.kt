package `in`.satishyadav.sanket.ui.theme

import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeResolverTest {

    @Test
    fun `explicit DAY mode is always light`() {
        assertFalse(ThemeResolver.isDarkTheme(ThemeMode.DAY, LocalTime.of(0, 0)))
        assertFalse(ThemeResolver.isDarkTheme(ThemeMode.DAY, LocalTime.of(22, 30)))
    }

    @Test
    fun `explicit NIGHT mode is always dark`() {
        assertTrue(ThemeResolver.isDarkTheme(ThemeMode.NIGHT, LocalTime.of(12, 0)))
        assertTrue(ThemeResolver.isDarkTheme(ThemeMode.NIGHT, LocalTime.of(6, 0)))
    }

    @Test
    fun `AUTO mode resolves Day from 06_00 inclusive to 18_00 exclusive`() {
        assertFalse(ThemeResolver.isDarkTheme(ThemeMode.AUTO, LocalTime.of(6, 0)))
        assertFalse(ThemeResolver.isDarkTheme(ThemeMode.AUTO, LocalTime.of(12, 0)))
        assertFalse(ThemeResolver.isDarkTheme(ThemeMode.AUTO, LocalTime.of(17, 59, 59)))
    }

    @Test
    fun `AUTO mode resolves Night from 18_00 inclusive to 06_00 exclusive`() {
        assertTrue(ThemeResolver.isDarkTheme(ThemeMode.AUTO, LocalTime.of(18, 0)))
        assertTrue(ThemeResolver.isDarkTheme(ThemeMode.AUTO, LocalTime.of(23, 59, 59)))
        assertTrue(ThemeResolver.isDarkTheme(ThemeMode.AUTO, LocalTime.of(0, 0)))
        assertTrue(ThemeResolver.isDarkTheme(ThemeMode.AUTO, LocalTime.of(5, 59, 59)))
    }

    @Test
    fun `millisUntilNextBoundary computes exact delay across all three segments`() {
        val date = LocalDate.of(2026, 12, 30)

        val beforeDawn = ZonedDateTime.of(date, LocalTime.of(5, 30), ZoneOffset.UTC)
        assertEquals(30L * 60L * 1000L, ThemeResolver.millisUntilNextBoundary(beforeDawn))

        val midDay = ZonedDateTime.of(date, LocalTime.of(17, 0), ZoneOffset.UTC)
        assertEquals(60L * 60L * 1000L, ThemeResolver.millisUntilNextBoundary(midDay))

        val lateNight = ZonedDateTime.of(date, LocalTime.of(23, 0), ZoneOffset.UTC)
        assertEquals(7L * 60L * 60L * 1000L, ThemeResolver.millisUntilNextBoundary(lateNight))
    }

    @Test
    fun `storage key fallbacks default safely to AUTO and COFFEE`() {
        assertEquals(ThemeMode.AUTO, ThemeMode.fromStorageKey(null))
        assertEquals(ThemeMode.AUTO, ThemeMode.fromStorageKey("unknown"))
        assertEquals(ThemeMode.DAY, ThemeMode.fromStorageKey("day"))
        assertEquals(ThemeMode.NIGHT, ThemeMode.fromStorageKey("night"))

        assertEquals(AppThemePalette.COFFEE, AppThemePalette.fromStorageKey(null))
        assertEquals(AppThemePalette.COFFEE, AppThemePalette.fromStorageKey("unknown"))
        assertEquals(AppThemePalette.SLATE_BLUE, AppThemePalette.fromStorageKey("slate_blue"))
        assertEquals(AppThemePalette.FOREST_SAGE, AppThemePalette.fromStorageKey("forest_sage"))
        assertEquals(AppThemePalette.CLASSIC_GRAY, AppThemePalette.fromStorageKey("classic_gray"))
    }
}
