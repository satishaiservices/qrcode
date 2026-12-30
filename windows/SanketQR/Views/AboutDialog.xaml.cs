using System.Windows;
using System.Windows.Controls;
using SanketQR.Services;

namespace SanketQR.Views;

public partial class AboutDialog : Window
{
    public AboutDialog()
    {
        InitializeComponent();
    }

    private void OnLinkClick(object sender, RoutedEventArgs e)
    {
        if (sender is not Button { Tag: string target })
        {
            return;
        }

        if (!SecuritySanitizer.TryLaunchConfirmedUri(target, out _))
        {
            var copyValue = target.StartsWith("mailto:", StringComparison.OrdinalIgnoreCase)
                ? target[7..]
                : target.StartsWith("tel:", StringComparison.OrdinalIgnoreCase)
                    ? target[4..]
                    : target;

            Clipboard.SetText(copyValue);
            FeedbackText.Text = $"No handler found — copied {copyValue} to clipboard.";
            FeedbackText.Visibility = Visibility.Visible;
        }
    }

    private void OnCloseClick(object sender, RoutedEventArgs e) => Close();
}
