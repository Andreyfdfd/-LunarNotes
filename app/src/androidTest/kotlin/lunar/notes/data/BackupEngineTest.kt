package lunar.notes.data

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import lunar.notes.domain.Note
import org.json.JSONObject
import org.junit.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupEngineTest {
    private fun database() = Room.inMemoryDatabaseBuilder(
        InstrumentationRegistry.getInstrumentation().targetContext,
        NotesDatabase::class.java
    ).build()

    @Test fun roundTripAndRejectUnsafeRestore() = runBlocking {
        val source = database()
        val target = database()
        try {
            val note = Note(title = "Луна", body = "Текст 🌙", createdAt = 1, pinned = true)
            Assert.assertTrue(RoomNoteRepository(source.notes()).save(note, null))
            source.organization().addFolder(FolderRow("f", "Папка"))
            source.organization().addTag(TagRow("t", "Тег"))
            source.organization().assignFolder(NoteFolderRow(note.id, "f"))
            source.organization().attachTag(NoteTagRow(note.id, "t"))
            val backup = BackupEngine(source).export()
            val engine = BackupEngine(target)
            val corrupt = JSONObject(backup).put("sha256", "invalid").toString()
            try {
                engine.restoreIntoEmptyDatabase(corrupt)
                Assert.fail("Corrupt backup accepted")
            } catch (_: IllegalArgumentException) {}
            Assert.assertTrue(target.notes().snapshot().isEmpty())
            engine.restoreIntoEmptyDatabase(backup)
            Assert.assertEquals(note, RoomNoteRepository(target.notes()).get(note.id))
            Assert.assertEquals(source.organization().snapshotFolders(), target.organization().snapshotFolders())
            Assert.assertEquals(source.organization().snapshotTags(), target.organization().snapshotTags())
            Assert.assertEquals(source.organization().snapshotFolderLinks(), target.organization().snapshotFolderLinks())
            Assert.assertEquals(source.organization().snapshotTagLinks(), target.organization().snapshotTagLinks())
            try {
                engine.restoreIntoEmptyDatabase(backup)
                Assert.fail("Nonempty restore accepted")
            } catch (_: IllegalArgumentException) {}
            Assert.assertEquals(note, RoomNoteRepository(target.notes()).get(note.id))
        } finally {
            source.close()
            target.close()
        }
    }
}
