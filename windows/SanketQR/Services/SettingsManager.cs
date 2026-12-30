using System.IO;
using System.Text.Json;
using SanketQR.Models;

namespace SanketQR.Services;

/// <summary>
/// 100% offline JSON settings manager storing configuration at %LocalAppData%\SanketQR\settings.json.
/// Uses atomic temp-file writes to avoid corrupting user preferences on unexpected exit.
/// </summary>
public sealed class SettingsManager
{
    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        WriteIndented = true,
        PropertyNameCaseInsensitive = true
    };

    private readonly object _sync = new();

    public string SettingsFilePath { get; }
    public AppSettings Current { get; private set; }

    public SettingsManager(string? customSettingsPath = null)
    {
        SettingsFilePath = string.IsNullOrWhiteSpace(customSettingsPath)
            ? GetDefaultSettingsPath()
            : customSettingsPath;

        Current = LoadFromDisk();
    }

    public static string GetDefaultSettingsPath()
    {
        var localAppData = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
        return Path.Combine(localAppData, "SanketQR", "settings.json");
    }

    public AppSettings LoadFromDisk()
    {
        lock (_sync)
        {
            if (!File.Exists(SettingsFilePath))
            {
                return new AppSettings();
            }

            try
            {
                var json = File.ReadAllText(SettingsFilePath);
                var loaded = JsonSerializer.Deserialize<AppSettings>(json, JsonOptions) ?? new AppSettings();
                loaded.Normalize();
                return loaded;
            }
            catch (Exception ex) when (ex is IOException or UnauthorizedAccessException or JsonException)
            {
                return new AppSettings();
            }
        }
    }

    public void Save()
    {
        lock (_sync)
        {
            Current.Normalize();
            var directory = Path.GetDirectoryName(SettingsFilePath);
            if (!string.IsNullOrWhiteSpace(directory))
            {
                Directory.CreateDirectory(directory);
            }

            var json = JsonSerializer.Serialize(Current, JsonOptions);
            var tempPath = SettingsFilePath + ".tmp";

            File.WriteAllText(tempPath, json);
            File.Move(tempPath, SettingsFilePath, overwrite: true);
        }
    }

    public void SetThemeMode(ThemeMode mode)
    {
        lock (_sync)
        {
            Current.ThemeMode = mode;
            Save();
        }
    }

    public void SetThemePalette(AppThemePalette palette)
    {
        lock (_sync)
        {
            Current.ThemePalette = palette;
            Save();
        }
    }

    public void AddRecentColor(string hexColor)
    {
        lock (_sync)
        {
            Current.AddRecentColor(hexColor);
            Save();
        }
    }

    public void Update(Action<AppSettings> mutate)
    {
        lock (_sync)
        {
            mutate(Current);
            Save();
        }
    }
}
