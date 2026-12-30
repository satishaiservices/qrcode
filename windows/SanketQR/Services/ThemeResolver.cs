using SanketQR.Models;

namespace SanketQR.Services;

/// <summary>
/// Pure time-based theme resolver for Sanket for Windows.
/// Auto schedule:
/// - Day:   06:00 (inclusive) – 18:00 (exclusive)
/// - Night: 18:00 (inclusive) – 06:00 (exclusive)
/// </summary>
public static class ThemeResolver
{
    public const int DayStartHour = 6;
    public const int NightStartHour = 18;

    public static readonly TimeOnly DayStart = new(DayStartHour, 0);
    public static readonly TimeOnly NightStart = new(NightStartHour, 0);

    public static bool IsDarkTheme(ThemeMode mode, TimeOnly localTime) => mode switch
    {
        ThemeMode.Day => false,
        ThemeMode.Night => true,
        ThemeMode.Auto => IsNightTime(localTime),
        _ => IsNightTime(localTime)
    };

    public static bool IsNightTime(TimeOnly localTime) =>
        localTime < DayStart || localTime >= NightStart;

    /// <summary>
    /// Computes the exact delay until the next 06:00 or 18:00 local time boundary
    /// so Auto mode transitions cleanly without polling.
    /// </summary>
    public static TimeSpan DelayUntilNextBoundary(DateTime localNow)
    {
        var time = TimeOnly.FromDateTime(localNow);
        var date = DateOnly.FromDateTime(localNow);

        DateTime nextBoundary = time < DayStart
            ? date.ToDateTime(DayStart)
            : time < NightStart
                ? date.ToDateTime(NightStart)
                : date.AddDays(1).ToDateTime(DayStart);

        var delay = nextBoundary - localNow;
        return delay < TimeSpan.FromSeconds(1) ? TimeSpan.FromSeconds(1) : delay;
    }
}
