package `in`.satishyadav.sanket.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [HistoryEntry::class],
    version = 1,
    exportSchema = true
)
abstract class SanketDatabase : RoomDatabase() {

    abstract fun historyDao(): HistoryDao

    companion object {
        private const val DATABASE_NAME = "sanket_history.db"

        @Volatile
        private var instance: SanketDatabase? = null

        fun getInstance(context: Context): SanketDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SanketDatabase::class.java,
                    DATABASE_NAME
                ).build().also { db ->
                    instance = db
                }
            }
    }
}
