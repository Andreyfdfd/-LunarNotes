package lunar.notes.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import lunar.notes.domain.Note
import lunar.notes.domain.NoteRepository

@Entity(tableName = "notes")
data class NoteRow(
    @PrimaryKey val id: String,
    val title: String, val body: String,
    val createdAt: Long, val updatedAt: Long,
    val pinned: Boolean, val trashedAt: Long?, val revision: Long
) {
    fun domain() = Note(id, title, body, createdAt, updatedAt, pinned, trashedAt, revision)
}
private fun Note.row() = NoteRow(id, title, body, createdAt, updatedAt, pinned, trashedAt, revision)

@Dao
abstract class NotesDao {
    @Query("SELECT * FROM notes WHERE id = :id")
    abstract suspend fun get(id: String): NoteRow?
    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insert(row: NoteRow)
    @Update
    abstract suspend fun update(row: NoteRow)
    @Query("SELECT * FROM notes WHERE trashedAt IS NULL ORDER BY pinned DESC, updatedAt DESC, id")
    abstract fun active(): Flow<List<NoteRow>>
    @Query("SELECT * FROM notes WHERE trashedAt IS NOT NULL ORDER BY trashedAt DESC")
    abstract fun trash(): Flow<List<NoteRow>>
    @Query("SELECT * FROM notes WHERE trashedAt IS NULL AND (instr(lower(title), lower(:query)) > 0 OR instr(lower(body), lower(:query)) > 0) ORDER BY pinned DESC, updatedAt DESC")
    abstract suspend fun search(query: String): List<NoteRow>
    @Transaction
    open suspend fun save(row: NoteRow, expected: Long?): Boolean {
        val current = get(row.id)
        if (current == null) {
            if (expected != null || row.revision != 0L) return false
            insert(row)
        } else {
            if (expected != current.revision || row.revision != current.revision + 1) return false
            update(row)
        }
        return true
    }
}

@Database(entities = [NoteRow::class], version = 1, exportSchema = true)
abstract class NotesDatabase : RoomDatabase() {
    abstract fun notes(): NotesDao
    companion object {
        @Volatile private var instance: NotesDatabase? = null
        fun open(context: Context): NotesDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, NotesDatabase::class.java, "lunar-notes.db").build().also { instance = it }
        }
    }
}

class RoomNoteRepository(private val dao: NotesDao) : NoteRepository {
    override suspend fun get(id: String) = dao.get(id)?.domain()
    override suspend fun save(note: Note, expectedRevision: Long?) = dao.save(note.row(), expectedRevision)
    override suspend fun search(query: String) = dao.search(query).map { it.domain() }
}
