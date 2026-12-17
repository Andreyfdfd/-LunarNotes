package lunar.notes.data

import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

class BackupEngine(private val db: NotesDatabase) {
    private fun digest(value: String): String = MessageDigest.getInstance("SHA-256")
        .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }

    suspend fun export(): String = db.withTransaction {
        val org = db.organization()
        val payload = JSONObject()
            .put("notes", JSONArray(db.notes().snapshot().map {
                JSONObject().put("id", it.id).put("title", it.title).put("body", it.body)
                    .put("createdAt", it.createdAt).put("updatedAt", it.updatedAt)
                    .put("pinned", it.pinned).put("trashedAt", it.trashedAt ?: JSONObject.NULL)
                    .put("revision", it.revision)
            }))
            .put("folders", JSONArray(org.snapshotFolders().map { JSONObject().put("id", it.id).put("name", it.name) }))
            .put("tags", JSONArray(org.snapshotTags().map { JSONObject().put("id", it.id).put("name", it.name) }))
            .put("folderLinks", JSONArray(org.snapshotFolderLinks().map { JSONObject().put("noteId", it.noteId).put("folderId", it.folderId) }))
            .put("tagLinks", JSONArray(org.snapshotTagLinks().map { JSONObject().put("noteId", it.noteId).put("tagId", it.tagId) }))
            .toString()
        JSONObject().put("format", "lunar-notes").put("version", 1)
            .put("payload", payload).put("sha256", digest(payload)).toString()
    }

    suspend fun restoreIntoEmptyDatabase(backup: String) {
        require(backup.toByteArray(Charsets.UTF_8).size <= 32 * 1024 * 1024)
        val envelope = JSONObject(backup)
        require(envelope.getString("format") == "lunar-notes" && envelope.getInt("version") == 1)
        val payload = envelope.getString("payload")
        require(digest(payload) == envelope.getString("sha256")) { "Checksum mismatch" }
        val data = JSONObject(payload)
        fun rows(key: String): List<JSONObject> {
            val array = data.getJSONArray(key)
            return (0 until array.length()).map { array.getJSONObject(it) }
        }
        db.withTransaction {
            val dao = db.notes()
            val org = db.organization()
            require(dao.snapshot().isEmpty() && org.snapshotFolders().isEmpty() && org.snapshotTags().isEmpty()) { "Restore requires an empty database" }
            for (row in rows("notes")) {
                val revision = row.getLong("revision")
                require(revision >= 0)
                dao.insert(NoteRow(row.getString("id"), row.getString("title"), row.getString("body"),
                    row.getLong("createdAt"), row.getLong("updatedAt"), row.getBoolean("pinned"),
                    if (row.isNull("trashedAt")) null else row.getLong("trashedAt"), revision))
            }
            for (row in rows("folders")) org.addFolder(FolderRow(row.getString("id"), row.getString("name")))
            for (row in rows("tags")) org.addTag(TagRow(row.getString("id"), row.getString("name")))
            for (row in rows("folderLinks")) org.assignFolder(NoteFolderRow(row.getString("noteId"), row.getString("folderId")))
            for (row in rows("tagLinks")) org.attachTag(NoteTagRow(row.getString("noteId"), row.getString("tagId")))
        }
    }
}
