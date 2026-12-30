using System.IO;
using Microsoft.Data.Sqlite;
using SanketQR.Models;

namespace SanketQR.Services;

/// <summary>
/// Offline SQLite repository storing scan & generation history at %LocalAppData%\SanketQR\history.db.
/// All queries are strictly parameterized ($param) to prevent SQL injection.
/// </summary>
public sealed class HistoryRepository
{
    private readonly string _databasePath;
    private readonly string _connectionString;
    private readonly object _initLock = new();
    private bool _initialized;

    public string DatabasePath => _databasePath;

    public HistoryRepository(string? customDatabasePath = null, bool disablePooling = false)
    {
        _databasePath = string.IsNullOrWhiteSpace(customDatabasePath)
            ? GetDefaultDatabasePath()
            : customDatabasePath;

        var builder = new SqliteConnectionStringBuilder
        {
            DataSource = _databasePath,
            Mode = SqliteOpenMode.ReadWriteCreate
        };
        if (disablePooling)
        {
            builder.Pooling = false;
        }

        _connectionString = builder.ToString();
    }

    public static string GetDefaultDatabasePath()
    {
        var localAppData = Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData);
        return Path.Combine(localAppData, "SanketQR", "history.db");
    }

    public void Initialize()
    {
        lock (_initLock)
        {
            if (_initialized)
            {
                return;
            }

            var directory = Path.GetDirectoryName(_databasePath);
            if (!string.IsNullOrWhiteSpace(directory))
            {
                Directory.CreateDirectory(directory);
            }

            using var connection = new SqliteConnection(_connectionString);
            connection.Open();

            using var command = connection.CreateCommand();
            command.CommandText = """
                CREATE TABLE IF NOT EXISTS History (
                    Id INTEGER PRIMARY KEY AUTOINCREMENT,
                    Mode TEXT NOT NULL,
                    Direction TEXT NOT NULL,
                    Format TEXT NOT NULL,
                    RawContent TEXT NOT NULL,
                    Timestamp TEXT NOT NULL
                );
                CREATE INDEX IF NOT EXISTS IX_History_Timestamp ON History (Timestamp DESC);
                CREATE INDEX IF NOT EXISTS IX_History_Mode_Direction ON History (Mode, Direction);
                CREATE INDEX IF NOT EXISTS IX_History_Format ON History (Format);
                """;
            command.ExecuteNonQuery();
            _initialized = true;
        }
    }

    public long Insert(HistoryEntry entry)
    {
        ArgumentNullException.ThrowIfNull(entry);
        Initialize();

        var timestamp = string.IsNullOrWhiteSpace(entry.Timestamp)
            ? DateTimeOffset.UtcNow.ToString("O")
            : entry.Timestamp;

        using var connection = new SqliteConnection(_connectionString);
        connection.Open();

        using var command = connection.CreateCommand();
        command.CommandText = """
            INSERT INTO History (Mode, Direction, Format, RawContent, Timestamp)
            VALUES ($mode, $direction, $format, $rawContent, $timestamp);
            SELECT last_insert_rowid();
            """;
        command.Parameters.AddWithValue("$mode", entry.Mode);
        command.Parameters.AddWithValue("$direction", entry.Direction);
        command.Parameters.AddWithValue("$format", entry.Format);
        command.Parameters.AddWithValue("$rawContent", entry.RawContent);
        command.Parameters.AddWithValue("$timestamp", timestamp);

        var id = Convert.ToInt64(command.ExecuteScalar());
        entry.Id = id;
        entry.Timestamp = timestamp;
        return id;
    }

    public List<HistoryEntry> GetAll() => SearchAndFilter(query: null, direction: null, mode: null);

    public List<HistoryEntry> SearchAndFilter(string? query, string? direction, string? mode)
    {
        Initialize();

        var normalizedQuery = query?.Trim() ?? string.Empty;
        var normalizedDirection = direction?.Trim() ?? string.Empty;
        var normalizedMode = mode?.Trim() ?? string.Empty;

        using var connection = new SqliteConnection(_connectionString);
        connection.Open();

        using var command = connection.CreateCommand();
        command.CommandText = """
            SELECT Id, Mode, Direction, Format, RawContent, Timestamp
            FROM History
            WHERE ($query = '' OR RawContent LIKE '%' || $query || '%' COLLATE NOCASE OR Format LIKE '%' || $query || '%' COLLATE NOCASE)
              AND ($direction = '' OR Direction = $direction)
              AND ($mode = '' OR Mode = $mode)
            ORDER BY Timestamp DESC, Id DESC;
            """;
        command.Parameters.AddWithValue("$query", normalizedQuery);
        command.Parameters.AddWithValue("$direction", normalizedDirection);
        command.Parameters.AddWithValue("$mode", normalizedMode);

        var results = new List<HistoryEntry>();
        using var reader = command.ExecuteReader();
        while (reader.Read())
        {
            results.Add(new HistoryEntry
            {
                Id = reader.GetInt64(0),
                Mode = reader.GetString(1),
                Direction = reader.GetString(2),
                Format = reader.GetString(3),
                RawContent = reader.GetString(4),
                Timestamp = reader.GetString(5)
            });
        }

        return results;
    }

    public bool DeleteById(long id)
    {
        Initialize();

        using var connection = new SqliteConnection(_connectionString);
        connection.Open();

        using var command = connection.CreateCommand();
        command.CommandText = "DELETE FROM History WHERE Id = $id;";
        command.Parameters.AddWithValue("$id", id);

        return command.ExecuteNonQuery() > 0;
    }

    public int ClearAll()
    {
        Initialize();

        using var connection = new SqliteConnection(_connectionString);
        connection.Open();

        using var command = connection.CreateCommand();
        command.CommandText = "DELETE FROM History;";
        return command.ExecuteNonQuery();
    }
}
