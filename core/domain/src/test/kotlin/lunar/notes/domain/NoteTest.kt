package lunar.notes.domain

import kotlin.test.*

class NoteTest {
    @Test fun editPreservesIdentity() {
        val note = Note(createdAt = 10)
        val edited = note.edit("Заметка", "Текст", 20)
        assertEquals(note.id, edited.id)
        assertEquals(1L, edited.revision)
        assertEquals(20L, edited.updatedAt)
        assertEquals(edited, edited.edit("Заметка", "Текст", 30))
    }
    @Test fun trashRestorePreservesContent() {
        val note = Note(body = "text", createdAt = 10)
        val trashed = note.trash(20)
        assertEquals(20L, trashed.trashedAt)
        assertNull(trashed.restore().trashedAt)
        assertEquals(note.body, trashed.restore().body)
    }
}
