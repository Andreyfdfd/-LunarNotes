package lunar.notes.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import lunar.notes.domain.Note
import org.junit.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NotesDatabaseTest {
    private lateinit var db: NotesDatabase
    private lateinit var repo: RoomNoteRepository
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            NotesDatabase::class.java
        ).build()
        repo = RoomNoteRepository(db.notes())
    }
    @After fun close() { db.close() }

    @Test fun saveAndRejectStaleRevision() = runBlocking {
        val original = Note(title = "ЧПУ", body = "Текст", createdAt = 1)
        Assert.assertTrue(repo.save(original, null))
        Assert.assertEquals(original, repo.get(original.id))
        val edited = original.edit("Новый заголовок", "Новый текст", 2)
        Assert.assertTrue(repo.save(edited, 0))
        Assert.assertFalse(repo.save(original.edit("Stale", "", 3), 0))
        Assert.assertEquals(edited, repo.get(original.id))
    }

    @Test fun trashAndRestore() = runBlocking {
        val note = Note(title = "Test", body = "Content", createdAt = 1)
        Assert.assertTrue(repo.save(note, null))
        val trashed = note.trash(2)
        Assert.assertTrue(repo.save(trashed, note.revision))
        Assert.assertTrue(repo.search("Test").isEmpty())
        val restored = trashed.restore()
        Assert.assertTrue(repo.save(restored, trashed.revision))
        Assert.assertEquals(restored, repo.get(note.id))
        Assert.assertEquals(listOf(restored), repo.search("Test"))
    }
}
