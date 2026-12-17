package lunar.notes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import lunar.notes.data.NotesDatabase
import lunar.notes.data.RoomNoteRepository
import lunar.notes.domain.Note

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = NotesDatabase.open(this).notes()
        val repo = RoomNoteRepository(dao)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFFFFDF00), onPrimary = Color(0xFF111114),
                background = Color(0xFF111114), onBackground = Color.White,
                surface = Color(0xFF19191D), onSurface = Color.White
            )) {
                val active by remember { dao.active() }.collectAsState(initial = emptyList())
                val deleted by remember { dao.trash() }.collectAsState(initial = emptyList())
                val scope = rememberCoroutineScope()
                var trash by remember { mutableStateOf(false) }
                var query by remember { mutableStateOf("") }
                var editing by remember { mutableStateOf<Note?>(null) }
                var title by rememberSaveable { mutableStateOf("") }
                var body by rememberSaveable { mutableStateOf("") }
                var editingId by rememberSaveable { mutableStateOf<String?>(null) }
                var busy by remember { mutableStateOf(false) }
                var error by remember { mutableStateOf(false) }
                fun open(note: Note) {
                    editing = note
                    editingId = note.id
                    title = note.title
                    body = note.body
                    error = false
                }
                fun save(close: Boolean) {
                    val old = editing ?: return
                    if (busy) return
                    busy = true
                    error = false
                    scope.launch {
                        try {
                            val next = old.edit(title, body, System.currentTimeMillis())
                            if (next != old && !repo.save(next, old.revision)) error = true
                            else {
                                editing = if (close) null else next
                                if (close) editingId = null
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { error = true }
                        finally { busy = false }
                    }
                }
                LaunchedEffect(editingId) {
                    val id = editingId
                    if (id != null && editing == null) {
                        try {
                            editing = repo.get(id)
                            if (editing == null) { editingId = null; error = true }
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { error = true }
                    }
                }
                LaunchedEffect(editing?.id, editing?.revision, title, body, busy, error) {
                    val note = editing
                    if (note != null && !busy && !error && (title != note.title || body != note.body)) {
                        delay(600)
                        save(false)
                    }
                }
                BackHandler(editing != null || trash) {
                    if (editing != null) save(true) else trash = false
                }
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.safeDrawingPadding().imePadding().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary)
                        if (error) Text(stringResource(R.string.save_error), color = MaterialTheme.colorScheme.error)
                        if (editing != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { save(true) }, enabled = !busy) { Text(stringResource(R.string.back)) }
                                Button(onClick = { save(false) }, enabled = !busy) { Text(stringResource(if (busy) R.string.saving else R.string.save)) }
                            }
                            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.title)) }, singleLine = true, enabled = !busy)
                            OutlinedTextField(body, { body = it }, Modifier.fillMaxWidth().weight(1f),
                                label = { Text(stringResource(R.string.body)) }, enabled = !busy)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(enabled = !busy && !trash, onClick = {
                                    busy = true
                                    scope.launch {
                                        try {
                                            val note = Note(createdAt = System.currentTimeMillis())
                                            if (repo.save(note, null)) open(note) else error = true
                                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                        catch (e: Exception) { error = true }
                                        finally { busy = false }
                                    }
                                }) { Text(stringResource(R.string.new_note)) }
                                TextButton(onClick = { trash = !trash; error = false }) {
                                    Text(stringResource(if (trash) R.string.notes else R.string.trash))
                                }
                            }
                            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.search)) }, singleLine = true)
                            val rows = (if (trash) deleted else active).filter {
                                it.title.contains(query, ignoreCase = true) || it.body.contains(query, ignoreCase = true)
                            }
                            if (rows.isEmpty()) Text(stringResource(R.string.empty))
                            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(rows, key = { it.id }) { row ->
                                    val note = row.domain()
                                    Card(Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(12.dp)) {
                                            TextButton(enabled = !trash && !busy, onClick = { open(note) }) {
                                                Text(note.title.ifBlank { stringResource(R.string.untitled) })
                                            }
                                            Text(note.body.take(180), maxLines = 3)
                                            Row {
                                                if (!trash) TextButton(enabled = !busy, onClick = {
                                                    busy = true
                                                    scope.launch {
                                                        try {
                                                            error = !repo.save(note.copy(pinned = !note.pinned, revision = note.revision + 1), note.revision)
                                                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                                        catch (e: Exception) { error = true }
                                                        finally { busy = false }
                                                    }
                                                }) { Text(stringResource(if (note.pinned) R.string.unpin else R.string.pin)) }
                                                TextButton(enabled = !busy, onClick = {
                                                    busy = true
                                                    scope.launch {
                                                        try {
                                                            val next = if (trash) note.restore() else note.trash(System.currentTimeMillis())
                                                            error = !repo.save(next, note.revision)
                                                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                                                        catch (e: Exception) { error = true }
                                                        finally { busy = false }
                                                    }
                                                }) { Text(stringResource(if (trash) R.string.restore else R.string.delete)) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
