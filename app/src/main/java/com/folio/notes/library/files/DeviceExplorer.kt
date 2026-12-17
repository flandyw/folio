@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.folio.notes.library.files

import com.folio.notes.ui.FilterChip
import com.folio.notes.ui.Button
import com.folio.notes.ui.FilledTonalButton
import com.folio.notes.ui.FolioIcons
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.folio.notes.app.AppPrefs
import com.folio.notes.app.FolioState
import com.folio.notes.app.FolioViewModel
import com.folio.notes.app.NameDialog
import com.folio.notes.input.guardUiTouches
import com.folio.notes.library.libraryLastEditedLabel
import com.folio.notes.storage.SharedStorageRules
import com.folio.notes.ui.FolioDestinationInset
import com.folio.notes.ui.FolioMenuItem
import com.folio.notes.ui.FolioMenuPopover
import com.folio.notes.ui.FolioRevealRow
import com.folio.notes.ui.FolioShapes
import com.folio.notes.ui.FolioSpacing
import com.folio.notes.ui.IconButton
import com.folio.notes.ui.RevealActionButton
import com.folio.notes.ui.RevealActionWidth
import com.folio.notes.ui.TextButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class FileSort(val label: String) { NAME("Name A–Z"), RECENT("Last modified"), SIZE("Largest first") }
private const val EXPLORER_FILE_FORMAT = "explorer.fileFormat"
private data class DeviceClipboard(val file: DeviceFile, val parent: String, val move: Boolean)
private data class DeviceLocation(val tree: String, val name: String, val available: Boolean)

@Composable internal fun DeviceExplorer(state: FolioState, model: FolioViewModel, onImport: () -> Unit, onImportArchive: () -> Unit, onShelf: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("preferences", 0) }
    val files = remember(context) { DeviceFiles(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val tabletStorage = remember(context) { TabletStorage(context.applicationContext) }
    var fullAccess by remember { mutableStateOf(tabletStorage.granted()) }
    var waitingForAccess by rememberSaveable { mutableStateOf(false) }
    var trees by remember { mutableStateOf(AppPrefs.explorerLocations(prefs.getStringSet(AppPrefs.EXPLORER_LOCATIONS, emptySet())).toList()) }
    var locationsLoading by remember { mutableStateOf(trees.isNotEmpty()) }
    var clipboard by remember { mutableStateOf<DeviceClipboard?>(null) }
    var locations by remember { mutableStateOf(emptyList<DeviceLocation>()) }
    var activeTree by rememberSaveable { mutableStateOf<String?>(null) }
    var pathUris by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var pathNames by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(AppPrefs.explorerSort(prefs.getString(AppPrefs.EXPLORER_SORT, null))) }
    var format by rememberSaveable {
        mutableStateOf(FileFormat.fromPreference(prefs.getString(EXPLORER_FILE_FORMAT, null),
            prefs.getBoolean(AppPrefs.EXPLORER_PDF_ONLY, AppPrefs.DEFAULT_EXPLORER_PDF_ONLY)))
    }
    fun chooseFormat(option: FileFormat) {
        format = option
        prefs.edit().putString(EXPLORER_FILE_FORMAT, option.name).apply()
    }
    // Like the shelf, the explorer reopens the way it was left.
    LaunchedEffect(sort) { prefs.edit().putString(AppPrefs.EXPLORER_SORT, sort.name).apply() }
    var showHiddenFolders by rememberSaveable { mutableStateOf(prefs.getBoolean(AppPrefs.EXPLORER_SHOW_HIDDEN_FOLDERS, AppPrefs.DEFAULT_EXPLORER_SHOW_HIDDEN_FOLDERS)) }
    var selectedUris by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var children by remember { mutableStateOf(emptyList<DeviceFile>()) }
    var loadedFolder by remember { mutableStateOf<String?>(null) }
    var parent by remember { mutableStateOf<DeviceFile?>(null) }
    var loading by remember { mutableStateOf(false) }
    var changing by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var newFolder by remember { mutableStateOf(false) }
    var rename by remember { mutableStateOf<DeviceFile?>(null) }
    var delete by remember { mutableStateOf<DeviceFile?>(null) }
    var forget by remember { mutableStateOf<DeviceLocation?>(null) }
    var importFile by remember { mutableStateOf<DeviceFile?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    val current = pathUris.lastOrNull()
    fun rememberTrees(next: List<String>) {
        trees = AppPrefs.explorerLocations(next.toSet()).toList()
        prefs.edit().putStringSet(AppPrefs.EXPLORER_LOCATIONS, trees.toSet()).apply()
    }
    fun clearSelection() { selectedUris = emptyList(); selecting = false }
    fun visit(tree: String, name: String) {
        activeTree = tree; pathUris = listOf(files.root(Uri.parse(tree)).toString()); pathNames = listOf(name); query = ""; clearSelection()
    }
    fun updateAccess() {
        fullAccess = tabletStorage.granted()
        if (fullAccess && waitingForAccess) {
            waitingForAccess = false
            visit(Uri.fromFile(Environment.getExternalStorageDirectory()).toString(), "Internal storage")
        }
        refresh++
    }
    // A denied or cancelled request ends here, so a later resume never jumps into Internal storage.
    fun accessResult() { updateAccess(); waitingForAccess = false }
    val accessSettings = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { accessResult() }
    val legacyAccess = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { accessResult() }
    val lifecycle = LocalLifecycleOwner.current
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) updateAccess() }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    fun requestAccess() {
        waitingForAccess = !fullAccess
        if (Build.VERSION.SDK_INT < 30) legacyAccess.launch(TabletStorage.legacyPermissions)
        else try { accessSettings.launch(tabletStorage.settingsIntent()) }
        catch (_: ActivityNotFoundException) {
            try { accessSettings.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
            catch (_: ActivityNotFoundException) { waitingForAccess = false; model.reportError("Open Android settings → Special app access → All files access → Folio") }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) scope.launch {
            try {
                if (uri.toString() !in trees && trees.size >= 32) { model.reportError("Disconnect a folder before connecting another"); return@launch }
                // Keep the provider's actual offered grants; some locations are read-only.
                try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
                catch (_: SecurityException) { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                val root = files.info(files.root(uri))
                rememberTrees(trees + uri.toString())
                visit(uri.toString(), root.name)
                refresh++
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { model.reportError("Couldn't connect this folder: ${e.message.orEmpty()}") }
        }
    }
    LaunchedEffect(trees, refresh, fullAccess) {
        locationsLoading = trees.isNotEmpty() || fullAccess
        val disk = if (fullAccess) withContext(Dispatchers.IO) { tabletStorage.volumes() }.map { DeviceLocation(it.uri.toString(), it.name, true) } else emptyList()
        locations = disk + trees.map { tree ->
            try { DeviceLocation(tree, files.info(files.root(Uri.parse(tree))).name, true) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { DeviceLocation(tree, "Unavailable folder", false) }
        }.sortedBy { it.name.lowercase() }
        locationsLoading = false
    }
    LaunchedEffect(current, refresh, fullAccess) {
        children = emptyList(); loadedFolder = null; parent = null; error = null; loading = current != null
        if (current != null) try {
            val uri = Uri.parse(current)
            parent = files.info(uri)
            children = files.children(uri)
            loadedFolder = current
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = if (Uri.parse(current).scheme == "file")
            if (!fullAccess) "Enable all files access to browse this storage." else "Android doesn't allow access to this folder, or the storage is disconnected."
            else "This folder may have moved, or access has expired. Reconnect it or try again." }
        finally { loading = false }
    }
    val visible = remember(children, query, format, sort, showHiddenFolders) {
        visibleFiles(children, query, format, showHiddenFolders, DeviceFile::name, DeviceFile::directory, DeviceFile::pdf, DeviceFile::archive)
            .sortedWith(compareByDescending<DeviceFile> { it.directory }.then(when (sort) {
                FileSort.NAME -> compareBy { it.name.lowercase() }
                FileSort.RECENT -> compareByDescending { it.modified }
                FileSort.SIZE -> compareByDescending { it.size }
            }).thenBy { it.name.lowercase() }.thenBy { it.uri.toString() })
    }
    val folderSummary = remember(visible) { summarizeFolder(visible, DeviceFile::directory, DeviceFile::size) }
    val quickSelectPdfs = remember(visible) { importablePdfs(visible, DeviceFile::pdf, DeviceFile::importable) }
    val selection = visible.filter { it.uri.toString() in selectedUris }
    LaunchedEffect(visible, loadedFolder) { selectedUris = keptSelection(selectedUris, visible.map { it.uri.toString() }, loadedFolder != null && loadedFolder == current) }
    fun toggle(file: DeviceFile) { val id = file.uri.toString(); selectedUris = if (id in selectedUris) selectedUris - id else selectedUris + id }
    fun back() {
        if (changing) return
        when {
            selecting -> clearSelection()
            query.isNotBlank() -> query = ""
            pathUris.size > 1 -> { pathUris = pathUris.dropLast(1); pathNames = pathNames.dropLast(1) }
            current != null -> { activeTree = null; pathUris = emptyList(); pathNames = emptyList(); query = "" }
            else -> onShelf()
        }
    }
    BackHandler { back() }
    fun launchFile(file: DeviceFile, share: Boolean = false) {
        try {
            val uri = files.contentUri(file.uri)
            val intent = if (share) Intent(Intent.ACTION_SEND).setType(file.mime).putExtra(Intent.EXTRA_STREAM, uri)
                else Intent(Intent.ACTION_VIEW).setDataAndType(uri, file.mime)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            intent.clipData = ClipData.newUri(context.contentResolver, file.name, uri)
            context.startActivity(Intent.createChooser(intent, if (share) "Share ${file.name}" else "Open ${file.name}"))
        } catch (_: Exception) { model.reportError(if (share) "Couldn't share ${file.name}" else "Couldn't open ${file.name}") }
    }
    fun shareFiles(selection: List<DeviceFile>) {
        if (sharing || selection.isEmpty()) return
        sharing = true
        scope.launch {
            try {
                val uris = withContext(Dispatchers.IO) {
                    ArrayList(selection.map { file ->
                        check(!file.directory && !file.virtual) { "Couldn't share ${file.name}. Select ordinary files only." }
                        try {
                            files.contentUri(file.uri).also { uri ->
                                check(uri.scheme == "content")
                                checkNotNull(context.contentResolver.openAssetFileDescriptor(uri, "r")).close()
                            }
                        } catch (e: CancellationException) { throw e }
                        catch (_: Exception) { error("Couldn't share ${file.name}. Make sure the file is available and readable.") }
                    })
                }
                val mime = fileShareMimeType(selection.map(DeviceFile::mime))
                val intent = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.single())
                    else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                intent.type = mime
                intent.clipData = ClipData("Selected files", arrayOf(mime), ClipData.Item(uris.first())).apply {
                    for (index in 1 until uris.size) addItem(ClipData.Item(uris[index]))
                }
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                context.startActivity(Intent.createChooser(intent, "Share files"))
            } catch (e: CancellationException) { throw e }
            catch (e: IllegalStateException) { model.reportError(e.message ?: "Couldn't share the selected files") }
            catch (_: Exception) { model.reportError("Couldn't share the selected files") }
            finally { sharing = false }
        }
    }
    fun importFiles(selection: List<DeviceFile>) {
        if (state.busy || state.loading || state.loadFailed || changing) {
            model.reportError("Wait for the current operation to finish before importing.")
            return
        }
        try {
            val uris = selection.map { files.contentUri(it.uri) }
            if (selection.size == 1 && !selection.single().pdf) model.importArchive(uris.single())
            else model.preparePdfImport(uris)
            clearSelection()
        } catch (e: Exception) { model.reportError("Couldn't open this file: ${e.message.orEmpty()}") }
    }
    fun mutate(success: String, block: suspend () -> Unit) {
        if (changing) return
        changing = true
        scope.launch {
            try { block(); model.reportNotice(success) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { model.reportError("Couldn't change this file: ${e.message.orEmpty()}") }
            finally { changing = false; refresh++ }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 760.dp
        Row(Modifier.fillMaxSize()) {
            if (wide) Surface(Modifier.width(224.dp).fillMaxHeight().padding(start = FolioDestinationInset, bottom = FolioSpacing.dp12), shape = FolioShapes.shape, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                LazyColumn(contentPadding = PaddingValues(FolioSpacing.dp12), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                    item { Text("Locations", Modifier.padding(FolioSpacing.dp8), style = MaterialTheme.typography.titleSmall) }
                    item { ExplorerPlace("Tablet storage", FolioIcons.Tablet, current == null) { if (!changing) { activeTree = null; pathUris = emptyList(); pathNames = emptyList(); query = ""; clearSelection() } } }
                    items(locations, key = { it.tree }) { location -> ExplorerPlace(location.name, FolioIcons.FolderOpen, activeTree == location.tree) { if (!changing) { if (location.available) visit(location.tree, location.name) else if (Uri.parse(location.tree).scheme == "file") requestAccess() else picker.launch(Uri.parse(location.tree)) } } }
                    item { TextButton({ picker.launch(activeTree?.let(Uri::parse)) }, enabled = !changing) { Icon(FolioIcons.Plus, null); Spacer(Modifier.width(FolioSpacing.dp4)); Text("Connect folder") } }
                }
            }
            Column(Modifier.weight(1f).fillMaxHeight()) {
                Column(Modifier.padding(horizontal = FolioDestinationInset), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                    if (current != null) ExplorerBreadcrumbs(listOf("Locations" to { if (!changing) { activeTree = null; pathUris = emptyList(); pathNames = emptyList(); query = ""; clearSelection() } }) + pathNames.mapIndexed { index, name -> name to { if (!changing) { pathUris = pathUris.take(index + 1); pathNames = pathNames.take(index + 1); query = ""; clearSelection() } } })
                    else Text("Tablet storage", Modifier.padding(top = FolioSpacing.dp8), style = MaterialTheme.typography.titleMedium)
                    if (current == null && !fullAccess) Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Column(Modifier.fillMaxWidth().padding(FolioSpacing.dp16), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                            Text("Browse your whole tablet", style = MaterialTheme.typography.titleMedium)
                            Text("Enable all files access once to browse internal storage, Downloads, and connected SD or USB storage.", style = MaterialTheme.typography.bodyMedium)
                            Button({ requestAccess() }) { Icon(FolioIcons.FolderOpen, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Enable all files access") }
                        }
                    }
                    if (current != null) ExplorerSearch(query, { query = it }, "Search files in this folder")
                    if (current != null && loadedFolder == current && !loading) {
                        val (fileCount, folderCount, totalBytes) = folderSummary
                        val fileLabel = if (fileCount == 1) "file" else "files"
                        val folderLabel = if (folderCount == 1) "folder" else "folders"
                        Text("$fileCount $fileLabel · $folderCount $folderLabel · ${Formatter.formatShortFileSize(context, totalBytes)}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp4)) {
                        if (current == null && fullAccess) TextButton({ requestAccess() }) { Icon(FolioIcons.CheckCircle, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text("All files access") }
                        if (current == null) FilledTonalButton({ picker.launch(null) }, enabled = !changing) { Icon(FolioIcons.Plus, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text("Connect folder") }
                        if (current != null) {
                            FilledTonalButton({ newFolder = true }, enabled = !loading && !changing && parent?.supports(DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) == true) { Icon(FolioIcons.FolderAdd, null); Spacer(Modifier.width(FolioSpacing.dp8)); Text("New folder") }
                            IconButton({ refresh++ }, enabled = !loading && !changing) { Icon(FolioIcons.RotateRight, "Refresh files") }
                            Box {
                                var formatMenu by remember { mutableStateOf(false) }
                                TextButton({ formatMenu = true }) {
                                    Icon(FolioIcons.Filter, null)
                                    Spacer(Modifier.width(FolioSpacing.dp4))
                                    Text(format.label)
                                    Spacer(Modifier.width(FolioSpacing.dp4))
                                    Icon(FolioIcons.ChevronDown, null, Modifier.size(18.dp))
                                }
                                FolioMenuPopover(formatMenu, { formatMenu = false }, modifier = Modifier.guardUiTouches(), title = "File types") {
                                    FileFormat.entries.forEach { option ->
                                        FolioMenuItem({ Text(option.label) }, { chooseFormat(option); formatMenu = false }, selected = format == option)
                                    }
                                }
                            }
                            FilterChip(showHiddenFolders, {
                                showHiddenFolders = !showHiddenFolders
                                prefs.edit().putBoolean(AppPrefs.EXPLORER_SHOW_HIDDEN_FOLDERS, showHiddenFolders).apply()
                            }, { Text("Show hidden folders", maxLines = 1, softWrap = false) },
                                leadingIcon = { Icon(if (showHiddenFolders) FolioIcons.Check else FolioIcons.Hidden, null, Modifier.size(18.dp)) })
                            Box {
                                TextButton({ sortMenu = true }) { Icon(FolioIcons.Sort, null); Spacer(Modifier.width(FolioSpacing.dp4)); Text(sort.label) }
                                FolioMenuPopover(sortMenu, { sortMenu = false }, modifier = Modifier.guardUiTouches(), title = "Sort files") { FileSort.entries.forEach { option -> FolioMenuItem({ Text(option.label) }, { sort = option; sortMenu = false }, selected = sort == option) } }
                            }
                            TextButton({ selecting = !selecting; selectedUris = emptyList() }, enabled = !loading && !changing && (selecting || visible.any { !it.directory })) { Text(if (selecting) "Done" else "Select") }
                        }
                    }
                    clipboard?.let { clip ->
                        Surface(shape = FolioShapes.shape, color = MaterialTheme.colorScheme.secondaryContainer) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = FolioSpacing.dp12, vertical = FolioSpacing.dp4), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (clip.move) "Move · ${clip.file.name}" else "Copy · ${clip.file.name}", style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Browse to a destination, then paste", style = MaterialTheme.typography.bodySmall)
                                }
                                TextButton({
                                    val destination = current?.let(Uri::parse)
                                    if (destination != null) mutate(if (clip.move) "File moved" else "File copied") {
                                        files.copy(clip.file, destination)
                                        if (clip.move) try { files.delete(clip.file) }
                                        catch (e: Exception) { clipboard = null; error("A copy was saved here, but the original couldn't be removed. ${e.message.orEmpty()}") }
                                        clipboard = null
                                    }
                                }, enabled = current != null && (!clip.move || current != clip.parent) && !loading && !changing && parent?.supports(DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE) == true) { Text("Paste") }
                                IconButton({ clipboard = null }, enabled = !changing) { Icon(FolioIcons.Close, "Cancel file transfer") }
                            }
                        }
                    }
                    if (changing) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) { LoadingIndicator(Modifier.size(32.dp)); Text("Updating files…", style = MaterialTheme.typography.bodySmall) }
                }
                var revealedUri by remember(current) { mutableStateOf<String?>(null) }
                val scroll = androidx.compose.foundation.lazy.rememberLazyListState()
                // Loading, error and the first frames after recreation measure against their own state: one placeholder
                // item would clamp the saved position to the top before the folder's files arrive.
                val placeholderScroll = androidx.compose.foundation.lazy.rememberLazyListState()
                val ready = loadedFolder == current
                // Saved with the list so a recreated screen keeps its scroll; only a real change of view returns to the top.
                val scrollKey = "$current|$query|${sort.name}|${format.name}|$showHiddenFolders"
                var scrolledFor by rememberSaveable { mutableStateOf(scrollKey) }
                LaunchedEffect(scrollKey) { if (scrolledFor != scrollKey) { scrolledFor = scrollKey; scroll.scrollToItem(0) } }
                LazyColumn(state = if (ready) scroll else placeholderScroll, modifier = Modifier.weight(1f), contentPadding = PaddingValues(FolioDestinationInset), verticalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                    if (current == null) {
                        item { Text("Browse tablet storage or connect a cloud folder. Copy PDFs and Folio backups into your library; other files open in their default app.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        items(locations, key = { it.tree }) { location ->
                            var menu by remember { mutableStateOf(false) }
                            ExplorerRow(location.name, if (location.available) "Tap to browse files and subfolders" else "Reconnect to restore access", FolioIcons.FolderOpen,
                                { if (location.available) visit(location.tree, location.name) else if (Uri.parse(location.tree).scheme == "file") requestAccess() else picker.launch(Uri.parse(location.tree)) }, trailing = {
                                    Box {
                                        IconButton({ menu = true }) { Icon(FolioIcons.MoreVertical, "Options for ${location.name}") }
                                        FolioMenuPopover(menu, { menu = false }, modifier = Modifier.guardUiTouches(), title = "Storage location") {
                                            if (Uri.parse(location.tree).scheme == "file") FolioMenuItem({ Text("Storage access settings") }, { menu = false; requestAccess() })
                                            else {
                                                FolioMenuItem({ Text("Reconnect") }, { menu = false; picker.launch(Uri.parse(location.tree)) })
                                                FolioMenuItem({ Text("Disconnect") }, { menu = false; forget = location })
                                            }
                                        }
                                    }
                                })
                        }
                        if (locationsLoading) item { Box(Modifier.fillMaxWidth().padding(FolioSpacing.dp24), contentAlignment = Alignment.Center) { LoadingIndicator() } }
                        if (locations.isEmpty() && !locationsLoading) item { ExplorerEmpty(FolioIcons.Tablet, "Your tablet, within reach", "Enable all files access above, or connect a folder from a document provider.") {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                TextButton(onImport) { Text("Choose PDF files") }
                                TextButton(onImportArchive) { Text("Choose Folio file") }
                            }
                        } }
                    } else if (loading) item { Box(Modifier.fillMaxWidth().padding(FolioSpacing.dp32), contentAlignment = Alignment.Center) { ContainedLoadingIndicator() } }
                    else if (error != null) item { ExplorerEmpty(FolioIcons.FolderOff, "Couldn't open this folder", error!!) {
                        Row { TextButton({ refresh++ }) { Text("Retry") }; Button({ if (Uri.parse(current).scheme == "file") requestAccess() else picker.launch(activeTree?.let(Uri::parse)) }) { Text(if (Uri.parse(current).scheme == "file") "Access settings" else "Reconnect") } }
                    } }
                    else {
                        if (visible.isEmpty()) item {
                            val hiddenFolders = !showHiddenFolders && children.any { it.directory && it.name.startsWith('.') }
                            val searching = query.isNotBlank()
                            val filtering = format != FileFormat.ALL
                            ExplorerEmpty(FolioIcons.FolderOpen,
                                if (searching || filtering) "No matching files" else if (hiddenFolders) "No visible files" else "This folder is empty",
                                when {
                                    searching && filtering -> "Nothing here matches your search and file type filter."
                                    searching -> "Nothing here matches your search."
                                    filtering -> "This folder has no files of the selected type."
                                    hiddenFolders -> "Turn on Show hidden folders to include dot-prefixed folders."
                                    else -> "Create a folder here, or add files using your tablet's file manager."
                                }) {
                                    // Each button lifts only its own filter, so the other one stays as chosen.
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(FolioSpacing.dp8)) {
                                        if (searching) TextButton({ query = "" }) { Text("Clear search") }
                                        if (filtering) TextButton({ chooseFormat(FileFormat.ALL) }) { Text("Show all file types") }
                                    }
                            }
                        }
                        items(visible, key = { it.uri.toString() }) { file ->
                            var menu by remember { mutableStateOf(false) }
                            val selected = file.uri.toString() in selectedUris
                            val detail = if (file.directory) "Folder" else buildList {
                                add(if (file.pdf) "PDF" else if (file.folio) "Folio notebook" else file.name.substringAfterLast('.', "File").uppercase())
                                if (file.size >= 0) add(Formatter.formatShortFileSize(context, file.size))
                                if (file.modified > 0) add(libraryLastEditedLabel(file.modified))
                            }.joinToString(" · ")
                            var confirmDelete by remember { mutableStateOf(false) }
                            val canImport = file.importable
                            val canRename = file.supports(DocumentsContract.Document.FLAG_SUPPORTS_RENAME)
                            val canDelete = file.supports(DocumentsContract.Document.FLAG_SUPPORTS_DELETE)
                            val key = file.uri.toString()
                            FolioRevealRow(revealed = revealedUri == key, onRevealedChange = { open -> revealedUri = if (open) key else if (revealedUri == key) null else revealedUri },
                                actionCount = listOf(canImport, !file.directory, canRename, canDelete).count { it },
                                enabled = !selecting && !changing, shape = FolioShapes.shape,
                                actions = {
                                    if (canImport) RevealActionButton(FolioIcons.Download, "Import") { revealedUri = null; importFile = file }
                                    if (!file.directory) RevealActionButton(FolioIcons.Share, "Share") { revealedUri = null; launchFile(file, true) }
                                    if (canRename) RevealActionButton(FolioIcons.Pen, "Rename") { revealedUri = null; rename = file }
                                    if (canDelete) Box(Modifier.width(RevealActionWidth).fillMaxHeight()) {
                                        RevealActionButton(FolioIcons.Delete, "Delete", destructive = true) { confirmDelete = true }
                                        FolioMenuPopover(confirmDelete, { confirmDelete = false }, modifier = Modifier.guardUiTouches(), title = "Delete “${file.name}”?") {
                                            Text(if (file.directory) "This deletes the folder and its contents. It can't be undone in Folio." else "This deletes the original file from this location. It can't be undone in Folio.",
                                                Modifier.padding(horizontal = FolioSpacing.dp12, vertical = FolioSpacing.dp4), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            FolioMenuItem({ Text("Delete") }, { confirmDelete = false; revealedUri = null; mutate("Deleted") { files.delete(file) } }, leadingIcon = { Icon(FolioIcons.Delete, null) }, destructive = true)
                                            FolioMenuItem({ Text("Keep") }, { confirmDelete = false })
                                        }
                                    }
                                }) {
                            Surface(shape = FolioShapes.shape, color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                                // In selection mode a file row is one checkbox target; the Checkbox inside only shows the state.
                                modifier = Modifier.fillMaxWidth().then(if (selecting && !file.directory) Modifier.toggleable(selected, enabled = !changing, role = Role.Checkbox) { toggle(file) }
                                    else Modifier.combinedClickable(enabled = !changing,
                                    onClickLabel = "Open ${file.name}",
                                    onClick = {
                                        when {
                                            file.directory -> { pathUris = pathUris + file.uri.toString(); pathNames = pathNames + file.name; query = ""; clearSelection() }
                                            file.importable -> importFile = file
                                            else -> launchFile(file)
                                        }
                                    }, onLongClickLabel = if (file.directory) null else "Select ${file.name}",
                                    onLongClick = if (file.directory) null else { { selecting = true; toggle(file) } }))) {
                                ListItem(headlineContent = { Text(file.name, maxLines = 2, overflow = TextOverflow.Ellipsis) }, supportingContent = { Text(detail, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingContent = { if (selecting && !file.directory) Checkbox(selected, null, enabled = !changing) else Icon(if (file.directory) FolioIcons.Folder else if (file.pdf) FolioIcons.Pdf else if (file.folio) FolioIcons.Book else FolioIcons.File, null, tint = MaterialTheme.colorScheme.primary) },
                                    trailingContent = { if (!selecting) Box {
                                        IconButton({ menu = true }, enabled = !changing) { Icon(FolioIcons.MoreVertical, "Options for ${file.name}") }
                                        FolioMenuPopover(menu, { menu = false }, modifier = Modifier.guardUiTouches(), title = "File actions") {
                                            if (!file.directory) {
                                                if (file.importable) FolioMenuItem({ Text("Import to Folio") }, { menu = false; importFile = file }, enabled = !state.busy && !state.loading && !state.loadFailed)
                                                FolioMenuItem({ Text("Open with…") }, { menu = false; launchFile(file) })
                                                if (!file.virtual) {
                                                    FolioMenuItem({ Text("Copy") }, { menu = false; clipboard = DeviceClipboard(file, current.orEmpty(), false) }, leadingIcon = { Icon(FolioIcons.Copy, null) })
                                                    if (file.supports(DocumentsContract.Document.FLAG_SUPPORTS_DELETE)) FolioMenuItem({ Text("Move") }, { menu = false; clipboard = DeviceClipboard(file, current.orEmpty(), true) }, leadingIcon = { Icon(FolioIcons.MoveToPage, null) })
                                                }
                                                FolioMenuItem({ Text("Share") }, { menu = false; launchFile(file, true) }, leadingIcon = { Icon(FolioIcons.Share, null) })
                                            }
                                            if (file.supports(DocumentsContract.Document.FLAG_SUPPORTS_RENAME)) FolioMenuItem({ Text("Rename") }, { menu = false; rename = file }, leadingIcon = { Icon(FolioIcons.Pen, null) })
                                            if (file.supports(DocumentsContract.Document.FLAG_SUPPORTS_DELETE)) FolioMenuItem({ Text("Delete") }, { menu = false; delete = file }, leadingIcon = { Icon(FolioIcons.Delete, null) }, destructive = true)
                                        }
                                    } }, colors = ListItemDefaults.colors(containerColor = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow))
                            }                            }
                        }
                    }
                }
                if (selecting) ExplorerSelectionBar(selection.size, folderSummary.fileCount,
                    { selectedUris = if (selection.size == folderSummary.fileCount) emptyList() else visible.filterNot { it.directory }.map { it.uri.toString() } }, { clearSelection() }) {
                    val selectedSize = Formatter.formatShortFileSize(context, selectedFileBytes(selection, DeviceFile::size))
                    Text("$selectedSize selected", style = MaterialTheme.typography.bodySmall)
                    TextButton({ shareFiles(selection) },
                        enabled = ready && !loading && !changing && !sharing && selection.isNotEmpty()) { Text("Share files") }
                    TextButton({ selectedUris = quickSelectPdfs.map { it.uri.toString() } },
                        enabled = ready && !loading && !changing && quickSelectPdfs.isNotEmpty()) { Text("Select PDFs") }
                    Button({ importFiles(selection) }, enabled = selection.isNotEmpty() && selection.none { it.virtual } &&
                        (selection.all { it.pdf } || selection.size == 1 && selection.single().archive) &&
                        !changing && !state.busy && !state.loading && !state.loadFailed) { Text(if (selection.size == 1 && !selection.single().pdf) "Import notebook" else "Import PDFs") }
                    Spacer(Modifier.width(FolioSpacing.dp8)); Text("Select PDFs together, or one Folio archive", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
    val nameError: (String) -> String? = { name -> runCatching { SharedStorageRules.validateName(name) }.exceptionOrNull()?.let { it.message ?: "Choose another name" } }
    if (newFolder) NameDialog("New device folder", "Inside ${pathNames.lastOrNull().orEmpty()}", "", "Create", { newFolder = false }, nameError) { name ->
        val uri = current?.let(Uri::parse)
        if (uri != null) { newFolder = false; mutate("Folder created") { files.createFolder(uri, name) } }
    }
    rename?.let { file -> NameDialog("Rename ${if (file.directory) "folder" else "file"}", if (file.directory) "" else "Keep the file extension so other apps can open it.", file.name, "Save", { rename = null }, nameError) { name ->
        rename = null; mutate("Renamed") { files.rename(file, name) }
    } }
    delete?.let { file -> ExplorerConfirm("Delete “${file.name}”?", if (file.directory) "This deletes the folder and its contents. It can't be undone in Folio." else "This deletes the original file from this location. It can't be undone in Folio.", "Delete", { delete = null }) { delete = null; mutate("Deleted") { files.delete(file) } } }
    forget?.let { location -> ExplorerConfirm("Disconnect “${location.name}”?", "Removes this shortcut from Files. Your files stay on the device, and you can reconnect anytime.", "Disconnect", { forget = null }) {
        // Other Folio features may hold a grant to the same tree, so don't revoke shared permissions.
        rememberTrees(trees.filterNot { it == location.tree }); forget = null
        if (activeTree == location.tree) { activeTree = null; pathUris = emptyList(); pathNames = emptyList(); query = ""; clearSelection() }
    } }
    importFile?.let { file -> AlertDialog(properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false), onDismissRequest = { importFile = null }, modifier = Modifier.guardUiTouches(), title = { Text(file.name) },
        text = { Text("Import a copy into your notebooks to read and write on it. The original stays in this folder.") },
        dismissButton = { FlowRow {
            TextButton({ importFile = null }) { Text("Cancel") }
            TextButton({ importFile = null; launchFile(file) }) { Text("Open with…") }
        } },
        confirmButton = { Button({ importFile = null; importFiles(listOf(file)) }, enabled = !state.busy && !state.loading && !state.loadFailed) { Text("Import to Folio") } }) }
}
