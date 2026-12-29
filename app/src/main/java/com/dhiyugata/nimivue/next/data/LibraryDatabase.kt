package com.dhiyugata.nimivue.next.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "library_items")
data class LibraryItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val watched: Boolean = false,
    val addedAt: Long = System.currentTimeMillis(),
)

@Dao
interface LibraryDao {
    @Query("SELECT * FROM library_items ORDER BY addedAt DESC, id DESC")
    fun observe(): Flow<List<LibraryItem>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun add(item: LibraryItem)

    @Query("UPDATE library_items SET watched = :watched WHERE id = :id")
    suspend fun mark(id: Long, watched: Boolean)

    @Query("DELETE FROM library_items WHERE id = :id")
    suspend fun remove(id: Long)
}

@Database(entities = [LibraryItem::class], version = 1, exportSchema = true)
abstract class LibraryDatabase : RoomDatabase() {
    abstract fun library(): LibraryDao
    companion object {
        @Volatile private var instance: LibraryDatabase? = null
        fun get(context: Context): LibraryDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, LibraryDatabase::class.java, "nimivue-next.db"
            ).build().also { instance = it }
        }
    }
}
