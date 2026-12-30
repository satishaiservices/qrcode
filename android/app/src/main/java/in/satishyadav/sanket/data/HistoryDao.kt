package `in`.satishyadav.sanket.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: HistoryEntry): Long

    @Query("SELECT * FROM history_entries ORDER BY timestamp DESC, id DESC")
    fun getAll(): Flow<List<HistoryEntry>>

    /**
     * Reactive search and filter query.
     * - Empty/blank [query] returns all entries matching the filters.
     * - Null or blank [direction] / [mode] disables that filter.
     */
    @Query(
        """
        SELECT * FROM history_entries
        WHERE (:query = '' OR rawContent LIKE '%' || :query || '%' OR format LIKE '%' || :query || '%')
          AND (:direction IS NULL OR :direction = '' OR direction = :direction)
          AND (:mode IS NULL OR :mode = '' OR mode = :mode)
        ORDER BY timestamp DESC, id DESC
        """
    )
    fun searchAndFilter(
        query: String = "",
        direction: String? = null,
        mode: String? = null
    ): Flow<List<HistoryEntry>>

    @Query("DELETE FROM history_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM history_entries")
    suspend fun clearAll()
}
