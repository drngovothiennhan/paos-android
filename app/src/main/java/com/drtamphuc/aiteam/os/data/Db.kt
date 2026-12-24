package com.drtamphuc.aiteam.os.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** Ghi chú giữ trên máy. [id] rỗng phía máy chủ được thay bằng "local-…" cho tới khi đẩy lên. */
@Entity(tableName = "notes")
data class Note(
    @PrimaryKey val id: String,
    val text: String,
    /** Mã băm bản máy chủ mà máy này đã thấy; null = chưa từng lên máy chủ. */
    val baseHash: String?,
    val dirty: Boolean,
    val deleted: Boolean = false,
    val updatedAt: Long,
) {
    val title: String get() = text.lineSequence().firstOrNull { it.isNotBlank() }?.trimStart('#', ' ') ?: "(trống)"
    val isLocalOnly: Boolean get() = id.startsWith(LOCAL_PREFIX)

    companion object { const val LOCAL_PREFIX = "local-" }
}

@Entity(tableName = "tasks")
data class Task(
    @PrimaryKey val id: String,
    val title: String,
    /** YYYY-MM-DD hoặc YYYY-MM-DD HH:mm, đúng định dạng sổ cam kết. */
    val due: String,
    val done: Boolean,
    /** Việc mới hoặc trạng thái hoàn thành chưa gửi. Hạn có cờ riêng. */
    val dirty: Boolean = false,
    @ColumnInfo(defaultValue = "0") val dueDirty: Boolean = false,
    /** Cho phép hoàn tác từ màn hình đã mở trước khi máy chủ cấp ID. */
    val localId: String? = null,
) {
    val isLocalOnly: Boolean get() = id.startsWith(Note.LOCAL_PREFIX)
    val pendingSync: Boolean get() = if (isLocalOnly) due.isNotBlank() && dirty else dirty || dueDirty
}

@Entity(tableName = "recordings")
data class Recording(
    @PrimaryKey val file: String,
    val title: String,
    val startedAt: Long,
    val seconds: Int,
    /** Các mốc đánh dấu (giây), dạng JSON. */
    val marks: String,
    val uploaded: Boolean = false,
    val error: String? = null,
)

/** Ghi nhớ sếp đã duyệt: chỉ đọc, chép từ máy chủ để tra khi mất mạng. */
@Entity(tableName = "memories")
data class Memory(
    @PrimaryKey val id: String,
    val text: String,
    val source: String,
    val savedAt: String,
)

@Dao
interface OsDao {
    @Query("SELECT * FROM notes WHERE deleted = 0 ORDER BY updatedAt DESC") fun notes(): Flow<List<Note>>
    @Query("SELECT * FROM notes") suspend fun allNotes(): List<Note>
    @Query("SELECT * FROM notes WHERE id = :id") suspend fun note(id: String): Note?
    @Upsert suspend fun put(note: Note)
    @Query("DELETE FROM notes WHERE id = :id") suspend fun dropNote(id: String)

    @Query("SELECT * FROM tasks WHERE done = 0 ORDER BY due") fun openTasks(): Flow<List<Task>>
    @Query("SELECT * FROM tasks ORDER BY done, CASE WHEN done = 0 THEN due END, due DESC") fun taskList(): Flow<List<Task>>
    @Query("SELECT * FROM tasks WHERE done = 0 ORDER BY due") suspend fun openTasksNow(): List<Task>
    @Query("SELECT * FROM tasks") suspend fun allTasks(): List<Task>
    @Query("SELECT * FROM tasks WHERE id = :id") suspend fun task(id: String): Task?
    @Query("UPDATE tasks SET done = :done, dirty = 1 WHERE id = :id OR localId = :id")
    suspend fun setTaskDone(id: String, done: Boolean): Int
    @Query("UPDATE tasks SET due = :due, dueDirty = 1 WHERE id = :id OR localId = :id")
    suspend fun setTaskDue(id: String, due: String): Int
    @Query("UPDATE tasks SET dirty = 0 WHERE id = :id AND done = :done")
    suspend fun confirmDone(id: String, done: Boolean)
    @Query("UPDATE tasks SET dueDirty = 0 WHERE id = :id AND due = :due")
    suspend fun confirmDue(id: String, due: String)
    @Query("SELECT title FROM tasks WHERE due = :due") suspend fun titlesDue(due: String): List<String>
    @Upsert suspend fun put(task: Task)
    @Query("DELETE FROM tasks WHERE id = :id") suspend fun dropTask(id: String)

    @Query("SELECT * FROM recordings ORDER BY startedAt DESC") fun recordings(): Flow<List<Recording>>
    @Query("SELECT * FROM recordings WHERE uploaded = 0") suspend fun pendingRecordings(): List<Recording>
    @Upsert suspend fun put(recording: Recording)
    @Query("DELETE FROM recordings WHERE file = :file") suspend fun dropRecording(file: String)

    @Query("SELECT * FROM memories ORDER BY savedAt DESC") fun memories(): Flow<List<Memory>>
    @Upsert suspend fun putMemories(items: List<Memory>)
    @Query("DELETE FROM memories") suspend fun clearMemories()
}

@Database(entities = [Note::class, Task::class, Recording::class, Memory::class], version = 2, exportSchema = false)
abstract class OsDb : RoomDatabase() {
    abstract fun dao(): OsDao

    companion object {
        private val migration1to2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN dueDirty INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE tasks ADD COLUMN localId TEXT")
            }
        }
        @Volatile private var instance: OsDb? = null

        /** Test chạy nhiều ca trong một tiến trình cần mở lại cơ sở dữ liệu. */
        internal fun reset() {
            instance?.close()
            instance = null
        }
        fun get(context: Context): OsDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, OsDb::class.java, "personalaios.db")
                .addMigrations(migration1to2)
                .build().also { instance = it }
        }
    }
}
