package lunar.notes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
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
import lunar.notes.data.*
import java.util.UUID
import lunar.notes.data.RoomNoteRepository
import lunar.notes.domain.Note

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = NotesDatabase.open(this).notes()
        val repo = RoomNoteRepository(dao)
        val backup = BackupEngine(NotesDatabase.open(this))
        val org = NotesDatabase.open(this).organization()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFFFFDF00), onPrimary = Color(0xFF111114),
                background = Color(0xFF111114), onBackground = Color.White,
                surface = Color(0xFF19191D), onSurface = Color.White
            )) {
                val active by remember { dao.active() }.collectAsState(initial = emptyList())
                val deleted by remember { dao.trash() }.collectAsState(initial = emptyList())
                val scope = rememberCoroutineScope()
                val folders by remember { org.folders() }.collectAsState(initial = emptyList())
                val tags by remember { org.tags() }.collectAsState(initial = emptyList())
                val folderLinks by remember { org.folderLinks() }.collectAsState(initial = emptyList())
                val tagLinks by remember { org.tagLinks() }.collectAsState(initial = emptyList())
                var folderFilter by rememberSaveable { mutableStateOf<String?>(null) }
                var tagFilter by rememberSaveable { mutableStateOf<String?>(null) }
                var sortTitle by rememberSaveable { mutableStateOf(false) }
                var organize by remember { mutableStateOf<Note?>(null) }
                var createKind by remember { mutableStateOf<String?>(null) }
                var newName by remember { mutableStateOf("") }
                var renameId by remember { mutableStateOf<String?>(null) }
                var removal by remember { mutableStateOf<Triple<String,String,String>?>(null) }
                var filtersOpen by remember { mutableStateOf(false) }
                var trash by remember { mutableStateOf(false) }
                var query by remember { mutableStateOf("") }
                var editing by remember { mutableStateOf<Note?>(null) }
                var title by rememberSaveable { mutableStateOf("") }
                var body by rememberSaveable { mutableStateOf("") }
                var editingId by rememberSaveable { mutableStateOf<String?>(null) }
                var busy by remember { mutableStateOf(false) }
                var closeRequested by remember { mutableStateOf(false) }
                var deleteRequest by remember { mutableStateOf<String?>(null) }
                var clearRequested by remember { mutableStateOf(false) }
                var settings by remember { mutableStateOf(false) }
                var foldersPage by rememberSaveable { mutableStateOf(false) }
                val preferences = remember { getSharedPreferences("lunar-ui", MODE_PRIVATE) }
                var motion by remember { mutableStateOf(preferences.getBoolean("motion", true)) }
                val headerAlpha by animateFloatAsState(targetValue = if (busy) 0.65f else 1f, animationSpec = tween(if (motion) 150 else 0), label = "header")
                val ru = java.util.Locale.getDefault().language == "ru"
                fun tr(r: String, e: String) = if (ru) r else e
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
                    if (busy) { if (close) closeRequested = true; return }
                    busy = true
                    error = false
                    scope.launch {
                        try {
                            val next = old.edit(title, body, System.currentTimeMillis())
                            if (next != old && !repo.save(next, old.revision)) error = true
                            else {
                                val finish = close || closeRequested
                                editing = if (finish) null else next
                                if (finish) editingId = null
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { error = true }
                        finally { busy = false; closeRequested = false }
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
                fun changeOrg(action: suspend () -> Unit) {
                    if (busy) return
                    busy = true
                    error = false
                    scope.launch {
                        try { action() }
                        catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (e: Exception) { error = true }
                        finally { busy = false }
                    }
                }
                if (createKind != null) {
                    AlertDialog(onDismissRequest = { createKind = null },
                        title = { Text(stringResource(if (createKind == "folder") R.string.new_folder else R.string.new_tag)) },
                        text = { OutlinedTextField(newName, { newName = it }, singleLine = true) },
                        confirmButton = { TextButton(enabled = newName.isNotBlank() && !busy, onClick = {
                            val name = newName.trim()
                            val kind = createKind
                            val id = renameId
                            renameId = null
                            createKind = null
                            changeOrg {
                                if (id != null) {
                                    if (kind == "folder") org.renameFolder(id, name) else org.renameTag(id, name)
                                } else if (kind == "folder") org.addFolder(FolderRow(UUID.randomUUID().toString(), name))
                                else org.addTag(TagRow(UUID.randomUUID().toString(), name))
                            }
                        }) { Text(stringResource(R.string.save)) } },
                        dismissButton = { TextButton(onClick = { createKind = null }) { Text(stringResource(R.string.back)) } })
                }
                removal?.let { (kind, id, name) ->
                    AlertDialog(onDismissRequest = { removal = null },
                        title = { Text(name) },
                        text = { Text(stringResource(R.string.remove_group_warning)) },
                        confirmButton = { TextButton(enabled = !busy, onClick = {
                            removal = null
                            changeOrg {
                                if (kind == "folder") { org.deleteFolder(id); if (folderFilter == id) folderFilter = null }
                                else { org.deleteTag(id); if (tagFilter == id) tagFilter = null }
                            }
                        }) { Text(stringResource(R.string.remove_group)) } },
                        dismissButton = { TextButton(onClick = { removal = null }) { Text(stringResource(R.string.back)) } })
                }
                organize?.let { note ->
                    AlertDialog(onDismissRequest = { organize = null },
                        title = { Text(stringResource(R.string.organize)) },
                        text = {
                            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                                item { Text(stringResource(R.string.folders)) }
                                item { TextButton(enabled = !busy, onClick = { changeOrg { org.clearFolder(note.id) } }) { Text(stringResource(R.string.no_folder)) } }
                                items(folders, key = { "f:" + it.id }) { folder ->
                                    val selected = folderLinks.any { it.noteId == note.id && it.folderId == folder.id }
                                    TextButton(enabled = !busy, onClick = { changeOrg { org.assignFolder(NoteFolderRow(note.id, folder.id)) } }) {
                                        Text((if (selected) "✓ " else "") + folder.name)
                                    }
                                }
                                item { Text(stringResource(R.string.tags)) }
                                items(tags, key = { "t:" + it.id }) { tag ->
                                    val selected = tagLinks.any { it.noteId == note.id && it.tagId == tag.id }
                                    Row {
                                        Checkbox(selected, enabled = !busy, onCheckedChange = { checked ->
                                            changeOrg {
                                                if (checked) org.attachTag(NoteTagRow(note.id, tag.id))
                                                else org.detachTag(note.id, tag.id)
                                            }
                                        })
                                        Text(tag.name, Modifier.padding(top = 12.dp))
                                    }
                                }
                            }
                        },
                        confirmButton = { TextButton(onClick = { organize = null }) { Text(stringResource(R.string.back)) } })
                }
                var backupDone by remember { mutableStateOf(false) }
                val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
                    if (uri != null) changeOrg {
                        backupDone = false
                        val data = backup.export()
                        withContext(Dispatchers.IO) {
                            requireNotNull(contentResolver.openOutputStream(uri, "wt")).use { it.write(data.toByteArray(Charsets.UTF_8)) }
                        }
                        backupDone = true
                    }
                }
                val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) changeOrg {
                        backupDone = false
                        val data = withContext(Dispatchers.IO) {
                            requireNotNull(contentResolver.openInputStream(uri)).use { input ->
                                val output = java.io.ByteArrayOutputStream()
                                val buffer = ByteArray(8192)
                                var count = input.read(buffer)
                                while (count != -1) {
                                    require(output.size() + count <= 32 * 1024 * 1024)
                                    output.write(buffer, 0, count)
                                    count = input.read(buffer)
                                }
                                output.toString("UTF-8")
                            }
                        }
                        backup.restoreIntoEmptyDatabase(data)
                        backupDone = true
                    }
                }
                if (deleteRequest != null || clearRequested) {
                    AlertDialog(
                        onDismissRequest = { deleteRequest = null; clearRequested = false },
                        title = { Text(tr("Удалить навсегда?", "Delete permanently?")) },
                        text = { Text(tr("Это действие нельзя отменить.", "This cannot be undone.")) },
                        confirmButton = { TextButton(enabled = !busy, onClick = {
                            val id = deleteRequest
                            val all = clearRequested
                            deleteRequest = null
                            clearRequested = false
                            changeOrg { if (all) dao.emptyTrash() else if (id != null) dao.permanentlyDelete(id) }
                        }) { Text(tr("Удалить", "Delete")) } },
                        dismissButton = { TextButton(onClick = { deleteRequest = null; clearRequested = false }) { Text(tr("Отмена", "Cancel")) } }
                    )
                }
                BackHandler(editing != null || trash || settings || foldersPage) {
                    if (editing != null) save(true) else if (settings) settings = false else { trash = false; foldersPage = false }
                }
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(Modifier.safeDrawingPadding().imePadding().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth().graphicsLayer { alpha = headerAlpha }, verticalAlignment = Alignment.CenterVertically) {
                            Text(if (editing != null) tr("Редактор", "Editor") else if (settings) tr("Настройки", "Settings") else if (trash) stringResource(R.string.trash) else if (foldersPage) stringResource(R.string.folders) else stringResource(R.string.app_name), Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
                            if (editing == null) TextButton(onClick = { settings = !settings }) { Text("⚙") }
                        }
                        if (error) Text(stringResource(R.string.save_error), color = MaterialTheme.colorScheme.error)
                        if (backupDone && !error) Text(stringResource(R.string.backup_done))
                        if (editing != null) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { save(true) }) { Text(stringResource(R.string.back)) }
                                Spacer(Modifier.weight(1f))
                                Text(if (busy) stringResource(R.string.saving) else if (error) tr("Не сохранено", "Not saved") else if (editing?.title == title && editing?.body == body) tr("Сохранено", "Saved") else tr("Изменения", "Changes"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(8.dp))
                                Button(onClick = { save(true) }) { Text(stringResource(R.string.save)) }
                            }
                            TextField(title, { title = it }, Modifier.fillMaxWidth(),
                                placeholder = { Text(stringResource(R.string.title)) }, singleLine = true,
                                textStyle = MaterialTheme.typography.headlineSmall, enabled = !busy,
                                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, disabledContainerColor = Color.Transparent))
                            HorizontalDivider(color = Color(0xFF303036))
                            TextField(body, { body = it }, Modifier.fillMaxWidth().weight(1f),
                                placeholder = { Text(stringResource(R.string.body)) }, enabled = !busy,
                                textStyle = MaterialTheme.typography.bodyLarge,
                                colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, disabledContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
                            Text(tr("Символов: ", "Characters: ") + body.length, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else if (settings) {
                            Text(tr("Данные и резервные копии", "Data and backups"), style = MaterialTheme.typography.titleMedium)
                            Card(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(tr("Заметки хранятся на устройстве.", "Notes are stored on your device."))
                                    Button(enabled = !busy, onClick = { exportLauncher.launch("LunarNotes-backup.json") }) { Text(stringResource(R.string.backup_export)) }
                                    OutlinedButton(enabled = !busy && active.isEmpty() && deleted.isEmpty() && folders.isEmpty() && tags.isEmpty(), onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text(stringResource(R.string.backup_import)) }
                                    Text(tr("Восстановление доступно только в пустой базе.", "Restore is available only in an empty database."), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(tr("Анимации", "Animations"), Modifier.weight(1f))
                                Switch(checked = motion, onCheckedChange = { motion = it; preferences.edit().putBoolean("motion", it).apply() })
                            }
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = { settings = false }) { Text(stringResource(R.string.back)) }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!trash && !foldersPage) Button(enabled = !busy, onClick = {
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

                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (trash && deleted.isNotEmpty()) TextButton(enabled = !busy, onClick = { clearRequested = true }) { Text(tr("Очистить корзину", "Empty trash")) }
                            }
                            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.search)) }, singleLine = true)
                            if (foldersPage) Row {
                                TextButton(onClick = { renameId = null; newName = ""; createKind = "folder" }) { Text(stringResource(R.string.new_folder)) }
                                TextButton(onClick = { newName = ""; createKind = "tag" }) { Text(stringResource(R.string.new_tag)) }
                                TextButton(onClick = { filtersOpen = !filtersOpen }) { Text(stringResource(R.string.filters)) }
                            }
                            if (!trash && (filtersOpen || foldersPage)) {
                                LazyColumn(Modifier.heightIn(max = 180.dp)) {
                                    item { TextButton(onClick = { folderFilter = null; tagFilter = null }) { Text(stringResource(R.string.all_notes)) } }
                                    items(folders, key = { "f:" + it.id }) { folder ->
                                        Row {
                                            TextButton(modifier = Modifier.weight(1f), onClick = { folderFilter = if (folderFilter == folder.id) null else folder.id }) { Text((if (folderFilter == folder.id) "✓ " else "") + folder.name) }
                                            TextButton(onClick = { renameId = folder.id; newName = folder.name; createKind = "folder" }) { Text(stringResource(R.string.rename_group)) }
                                            TextButton(onClick = { removal = Triple("folder", folder.id, folder.name) }) { Text(stringResource(R.string.remove_group)) }
                                        }
                                    }
                                    items(tags, key = { "t:" + it.id }) { tag ->
                                        Row {
                                            TextButton(modifier = Modifier.weight(1f), onClick = { tagFilter = if (tagFilter == tag.id) null else tag.id }) { Text((if (tagFilter == tag.id) "✓ #" else "#") + tag.name) }
                                            TextButton(onClick = { renameId = tag.id; newName = tag.name; createKind = "tag" }) { Text(stringResource(R.string.rename_group)) }
                                            TextButton(onClick = { removal = Triple("tag", tag.id, tag.name) }) { Text(stringResource(R.string.remove_group)) }
                                        }
                                    }
                                }
                                TextButton(onClick = { sortTitle = !sortTitle }) { Text(stringResource(if (sortTitle) R.string.sort_title else R.string.sort_recent)) }
                            }
                            val filtered = (if (trash) deleted else active).filter {
                                (trash || folderFilter == null || folderLinks.any { link -> link.noteId == it.id && link.folderId == folderFilter }) &&
                                (trash || tagFilter == null || tagLinks.any { link -> link.noteId == it.id && link.tagId == tagFilter }) && (
                                it.title.contains(query, ignoreCase = true) || it.body.contains(query, ignoreCase = true))
                            }
                            val rows = if (sortTitle) filtered.sortedWith(compareByDescending<NoteRow> { it.pinned }.thenBy { it.title.lowercase() }) else filtered
                            if (rows.isEmpty()) Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) { Text(stringResource(R.string.empty), color = Color(0xFFB8B8C0)) }
                            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(rows, key = { it.id }) { row ->
                                    val note = row.domain()
                                    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF19191D))) {
                                        Column(Modifier.padding(12.dp)) {
                                            Column(Modifier.fillMaxWidth().clickable(enabled = !trash && !busy) { open(note) }.padding(vertical = 8.dp)) {
                                                Text(note.title.ifBlank { stringResource(R.string.untitled) }, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                Text(note.body.take(180), maxLines = 3, overflow = TextOverflow.Ellipsis, color = Color(0xFFB8B8C0))
                                            }
                                            if (!trash) TextButton(onClick = { organize = note }) { Text(stringResource(R.string.organize)) }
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
                                                if (trash) TextButton(enabled = !busy, onClick = { deleteRequest = note.id }) { Text(tr("Удалить навсегда", "Delete forever")) }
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
                            NavigationBar(containerColor = Color(0xFF19191D)) {
                                NavigationBarItem(selected = !trash && !foldersPage, onClick = { trash = false; foldersPage = false; filtersOpen = false; folderFilter = null; tagFilter = null; query = "" }, icon = { Text("▤") }, label = { Text(stringResource(R.string.notes)) })
                                NavigationBarItem(selected = foldersPage, onClick = { trash = false; foldersPage = true; query = "" }, icon = { Text("▱") }, label = { Text(stringResource(R.string.folders)) })
                                NavigationBarItem(selected = trash, onClick = { trash = true; foldersPage = false; query = "" }, icon = { Text("♜") }, label = { Text(stringResource(R.string.trash)) })
                            }
                        }
                    }
                }
            }
        }
    }
}
