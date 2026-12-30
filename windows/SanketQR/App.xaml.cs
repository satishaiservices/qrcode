using System.Windows;
using SanketQR.Services;

namespace SanketQR;

public partial class App : Application
{
    public SettingsManager SettingsManager { get; } = new();
    public ThemeManager ThemeManager { get; }
    public HistoryRepository HistoryRepository { get; } = new();

    public App()
    {
        ThemeManager = new ThemeManager(SettingsManager);
    }

    protected override void OnStartup(StartupEventArgs e)
    {
        base.OnStartup(e);
        HistoryRepository.Initialize();
        ThemeManager.Apply(SettingsManager.Current.ThemeMode, SettingsManager.Current.ThemePalette);
    }

    protected override void OnExit(ExitEventArgs e)
    {
        ThemeManager.Dispose();
        base.OnExit(e);
    }
}
