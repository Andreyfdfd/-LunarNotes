package lunar.notes

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import lunar.notes.data.NotesDatabase
import lunar.notes.data.RoomNoteRepository
import lunar.notes.domain.Note
import org.junit.Assert.*
import org.junit.Test

class TrashRegressionTest {
    @Test fun deletionOnlyAffectsTrash() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            NotesDatabase::class.java
        ).build()
        try {
            val dao = db.notes()
            val repo = RoomNoteRepository(dao)
            val active = Note(createdAt = 100L)
            val first = Note(createdAt = 101L)
            val second = Note(createdAt = 102L)
            for (note in listOf(active, first, second)) assertTrue(repo.save(note, null))
            assertTrue(repo.save(first.trash(200L), first.revision))
            assertTrue(repo.save(second.trash(201L), second.revision))
            assertEquals(0, dao.permanentlyDelete(active.id))
            assertEquals(1, dao.permanentlyDelete(first.id))
            assertNull(repo.get(first.id))
            assertEquals(1, dao.emptyTrash())
            assertNull(repo.get(second.id))
            assertNotNull(repo.get(active.id))
            assertEquals(0, dao.emptyTrash())
        } finally {
            db.close()
        }
    }
}
