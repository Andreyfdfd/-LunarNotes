package lunar.notes.domain

import java.util.UUID

data class Note(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val body: String = "",
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    val pinned: Boolean = false,
    val trashedAt: Long? = null,
    val revision: Long = 0
) {
    fun edit(title: String, body: String, now: Long): Note =
        if (this.title == title && this.body == body) this
        else copy(title = title, body = body, updatedAt = maxOf(now, updatedAt), revision = revision + 1)
    fun trash(now: Long): Note = if (trashedAt != null) this else copy(trashedAt = now, revision = revision + 1)
    fun restore(): Note = if (trashedAt == null) this else copy(trashedAt = null, revision = revision + 1)
}

interface NoteRepository {
    suspend fun get(id: String): Note?
    suspend fun save(note: Note, expectedRevision: Long?): Boolean
    suspend fun search(query: String): List<Note>
}
