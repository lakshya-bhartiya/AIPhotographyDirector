package com.example.aiphotographydirector.data.local

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sessions")
data class Session(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val place: String,
    val mode: String,
    val createdAt: Long = System.currentTimeMillis()
)

/** Only the location of a file is stored, never the photo or video itself. */
@Entity(
    tableName = "captures",
    foreignKeys = [ForeignKey(entity = Session::class, parentColumns = ["id"],
        childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("sessionId")]
)
data class Capture(@PrimaryKey val uri: String, val sessionId: Long)

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY createdAt DESC")
    fun sessions(): Flow<List<Session>>

    @Query("SELECT uri FROM captures WHERE sessionId = :id")
    suspend fun captureUris(id: Long): List<String>

    @Insert suspend fun insert(session: Session): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(capture: Capture)
    @Delete suspend fun delete(session: Session)
}

// When a table changes, raise the version and add a Migration so data is kept.
@Database(entities = [Session::class, Capture::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao

    companion object {
        @Volatile private var instance: AppDatabase? = null
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "apd.db")
                .build().also { instance = it }
        }
    }
}
