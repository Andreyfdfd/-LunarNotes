package lunar.notes.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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
    @Query("DELETE FROM notes WHERE id = :id AND trashedAt IS NOT NULL")
    abstract suspend fun permanentlyDelete(id: String): Int

    @Query("DELETE FROM notes WHERE trashedAt IS NOT NULL")
    abstract suspend fun emptyTrash(): Int

    @Query("SELECT * FROM notes ORDER BY id")
    abstract suspend fun snapshot(): List<NoteRow>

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

@Entity(tableName = "folders")
data class FolderRow(@PrimaryKey val id: String, val name: String)

@Entity(tableName = "tags")
data class TagRow(@PrimaryKey val id: String, val name: String)

@Entity(tableName = "note_folders", foreignKeys = [
    ForeignKey(entity = NoteRow::class, parentColumns = ["id"], childColumns = ["noteId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(entity = FolderRow::class, parentColumns = ["id"], childColumns = ["folderId"], onDelete = ForeignKey.CASCADE)
], indices = [Index("folderId")])
data class NoteFolderRow(@PrimaryKey val noteId: String, val folderId: String)

@Entity(tableName = "note_tags", primaryKeys = ["noteId", "tagId"], foreignKeys = [
    ForeignKey(entity = NoteRow::class, parentColumns = ["id"], childColumns = ["noteId"], onDelete = ForeignKey.CASCADE),
    ForeignKey(entity = TagRow::class, parentColumns = ["id"], childColumns = ["tagId"], onDelete = ForeignKey.CASCADE)
], indices = [Index("tagId")])
data class NoteTagRow(val noteId: String, val tagId: String)

@Dao
interface OrganizationDao {
    @Query("SELECT * FROM folders ORDER BY id")
    suspend fun snapshotFolders(): List<FolderRow>
    @Query("SELECT * FROM tags ORDER BY id")
    suspend fun snapshotTags(): List<TagRow>
    @Query("SELECT * FROM note_folders ORDER BY noteId")
    suspend fun snapshotFolderLinks(): List<NoteFolderRow>
    @Query("SELECT * FROM note_tags ORDER BY noteId, tagId")
    suspend fun snapshotTagLinks(): List<NoteTagRow>

    @Query("UPDATE folders SET name = :name WHERE id = :id")
    suspend fun renameFolder(id: String, name: String)
    @Query("UPDATE tags SET name = :name WHERE id = :id")
    suspend fun renameTag(id: String, name: String)
    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun deleteFolder(id: String)
    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteTag(id: String)

    @Query("SELECT * FROM folders ORDER BY name")
    fun folders(): Flow<List<FolderRow>>
    @Query("SELECT * FROM tags ORDER BY name")
    fun tags(): Flow<List<TagRow>>
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun addFolder(folder: FolderRow)
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun addTag(tag: TagRow)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun assignFolder(link: NoteFolderRow)
    @Query("DELETE FROM note_folders WHERE noteId = :noteId")
    suspend fun clearFolder(noteId: String)
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun attachTag(link: NoteTagRow)
    @Query("DELETE FROM note_tags WHERE noteId = :noteId AND tagId = :tagId")
    suspend fun detachTag(noteId: String, tagId: String)
    @Query("SELECT * FROM note_folders")
    fun folderLinks(): Flow<List<NoteFolderRow>>
    @Query("SELECT * FROM note_tags")
    fun tagLinks(): Flow<List<NoteTagRow>>
}

@Database(entities = [NoteRow::class, FolderRow::class, TagRow::class, NoteFolderRow::class, NoteTagRow::class], version = 2, exportSchema = true)
abstract class NotesDatabase : RoomDatabase() {
    abstract fun notes(): NotesDao
    abstract fun organization(): OrganizationDao
    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS folders (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS tags (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS note_folders (noteId TEXT NOT NULL PRIMARY KEY, folderId TEXT NOT NULL, FOREIGN KEY(noteId) REFERENCES notes(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(folderId) REFERENCES folders(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_note_folders_folderId ON note_folders(folderId)")
                db.execSQL("CREATE TABLE IF NOT EXISTS note_tags (noteId TEXT NOT NULL, tagId TEXT NOT NULL, PRIMARY KEY(noteId, tagId), FOREIGN KEY(noteId) REFERENCES notes(id) ON UPDATE NO ACTION ON DELETE CASCADE, FOREIGN KEY(tagId) REFERENCES tags(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_note_tags_tagId ON note_tags(tagId)")
            }
        }
        @Volatile private var instance: NotesDatabase? = null
        fun open(context: Context): NotesDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, NotesDatabase::class.java, "lunar-notes.db").addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}

class RoomNoteRepository(private val dao: NotesDao) : NoteRepository {
    override suspend fun get(id: String) = dao.get(id)?.domain()
    override suspend fun save(note: Note, expectedRevision: Long?) = dao.save(note.row(), expectedRevision)
    override suspend fun search(query: String) = dao.search(query).map { it.domain() }
}
