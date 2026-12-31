package com.dhiyugata.nimivue.next

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dhiyugata.nimivue.next.extensions.Assessment
import com.dhiyugata.nimivue.next.extensions.RepositoryArtifactReview
import com.dhiyugata.nimivue.next.extensions.RepositoryMatch
import com.dhiyugata.nimivue.next.source.SignatureVerification
import com.dhiyugata.nimivue.next.playback.LocalPlayerActivity
import com.dhiyugata.nimivue.next.ui.Inspection
import com.dhiyugata.nimivue.next.ui.CatalogState
import com.dhiyugata.nimivue.next.ui.RepositoryReview
import com.dhiyugata.nimivue.next.ui.NextViewModel
import com.dhiyugata.nimivue.next.compat.CatalogFormat
import com.dhiyugata.nimivue.next.network.CatalogVideoTarget
import com.dhiyugata.nimivue.next.ui.RemoteCatalogState
import com.dhiyugata.nimivue.next.ui.RemoteDetailsState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF8ED9C5),
                onPrimary = Color(0xFF07382E),
                background = Color(0xFF101522),
                surface = Color(0xFF171E2E),
                surfaceVariant = Color(0xFF242D3D),
                secondary = Color(0xFFA5BDFF),
            )) {
                NextApp()
            }
        }
    }
}

@Composable
private fun NextApp(model: NextViewModel = viewModel()) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val entries by model.library.collectAsStateWithLifecycle()
    val error by model.libraryError.collectAsStateWithLifecycle()
    val inspection by model.inspection.collectAsStateWithLifecycle()
    val repositoryReview by model.repoReview.collectAsStateWithLifecycle()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(model::inspect)
    }
    val catalogState by model.catalog.collectAsStateWithLifecycle()
    val catalogPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(model::importCatalog)
    }
    val context = LocalContext.current
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri?.scheme == "content") {
            context.startActivity(LocalPlayerActivity.intent(context, uri))
        }
    }
    Scaffold(
        bottomBar = {
            NavigationBar {
                val labels = listOf("Library", "Extensions", "Player", "Browse", "Settings")
                labels.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Text(listOf("▤", "◇", "▶", "⌕", "⚙")[index]) },
                        label = { Text(label) },
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(18.dp))
            Text("NimiVue Next", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(24.dp))
            when (tab) {
                0 -> {
                    var title by rememberSaveable { mutableStateOf("") }
                    var search by rememberSaveable { mutableStateOf("") }
                    Text("Your library", style = MaterialTheme.typography.titleLarge)
                    Text("${entries.count { it.watched }} watched · ${entries.size} saved")
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = title, onValueChange = { title = it.take(200) },
                        label = { Text("Add a title") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (title.isNotBlank()) { model.add(title); title = "" }
                        }),
                    )
                    Button(enabled = title.isNotBlank(), onClick = {
                        model.add(title); title = ""
                    }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Add to library") }
                    OutlinedTextField(search, { search = it }, label = { Text("Search library") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Spacer(Modifier.height(12.dp))
                    val visible = entries.filter { it.title.contains(search.trim(), ignoreCase = true) }
                    if (visible.isEmpty()) Text(if (entries.isEmpty()) "Your library is empty." else "No matching titles.")
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(visible, key = { it.id }) { item ->
                            var confirm by remember { mutableStateOf(false) }
                            ElevatedCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                                    Text(if (item.watched) "Watched" else "Plan to watch")
                                    Row {
                                        TextButton(onClick = { model.toggle(item) }) { Text(if (item.watched) "Mark unwatched" else "Mark watched") }
                                        TextButton(onClick = { confirm = true }) { Text("Remove") }
                                    }
                                }
                            }
                            if (confirm) AlertDialog(
                                onDismissRequest = { confirm = false },
                                title = { Text("Remove title?") },
                                text = { Text(item.title) },
                                confirmButton = { TextButton(onClick = { model.remove(item); confirm = false }) { Text("Remove") } },
                                dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
                            )
                        }
                    }
                }
                1 -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item { RepositoryPanel(model) }
                        item {
                            HorizontalDivider()
                            Text("Extension review", style = MaterialTheme.typography.titleLarge)
                            Text("Choose an APK to verify its signer, digest and version against the reviewed repository. Exact matches can be handed to Android’s installer; NimiVue does not execute extension code.")
                            Button(
                                onClick = { picker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) },
                                enabled = inspection !is Inspection.Loading,
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                            ) { Text("Choose APK") }
                        }
                        item {
                            when (val state = inspection) {
                                Inspection.Idle -> Text("No file selected")
                                Inspection.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                                is Inspection.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
                                is Inspection.Done -> {
                                    val r = state.result
                                    val status = when (r.assessment) {
                                        Assessment.METADATA_MATCH -> "Reference metadata matches"
                                        Assessment.NOT_EXTENSION -> "Extension feature is missing"
                                        Assessment.INCOMPLETE -> "Source class metadata is missing"
                                        Assessment.UNKNOWN_VERSION -> "Unrecognized API version"
                                    }
                                    ElevatedCard(Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Text(status, style = MaterialTheme.typography.titleMedium)
                                            Text("Package: ${r.packageName}")
                                            Text("Version: ${r.version} (${r.versionCode})")
                                            Text("API hint: ${r.apiVersion ?: "Unknown"}")
                                            Text("SHA-256: ${r.sha256}")
                                            Text("Android-reported signer SHA-256:")
                                            if (r.reportedSignerSha256.isEmpty()) Text("Unavailable")
                                            else r.reportedSignerSha256.forEach { Text(it) }
                                            Text(if (r.signature.verification == SignatureVerification.VERIFIED)
                                                "APK signature verified" else "APK signature verification failed")
                                            if (r.signature.signerSha256.isNotEmpty()) {
                                                Text("Cryptographically verified signer SHA-256:")
                                                r.signature.signerSha256.sorted().forEach { Text(it) }
                                            }
                                            val match = RepositoryArtifactReview.evaluate(r,
                                                (repositoryReview as? RepositoryReview.Ready)?.preview)
                                            Text(when (match) {
                                                RepositoryMatch.INELIGIBLE -> "Not eligible for repository identity matching."
                                                RepositoryMatch.NO_PREVIEW -> "Review a repository to compare this APK."
                                                RepositoryMatch.NOT_LISTED -> "Package not listed in the current repository."
                                                RepositoryMatch.MISSING_DIGEST -> "Repository does not publish an artifact SHA-256."
                                                RepositoryMatch.MISMATCH -> "Package version, digest or signer differs."
                                                RepositoryMatch.EXACT_MATCH -> "Exact package, version, digest and signer match the current index."
                                            })
                                            Text("Identity evidence only. This APK runs as its own Android app; NimiVue does not load extension code.")
                                            if (match == RepositoryMatch.EXACT_MATCH) {
                                                val canInstall = android.os.Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()
                                                Button(onClick = {
                                                    if (!canInstall) {
                                                        context.startActivity(android.content.Intent(
                                                            android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                            android.net.Uri.parse("package:" + context.packageName),
                                                        ))
                                                    } else {
                                                        val install = android.content.Intent(android.content.Intent.ACTION_INSTALL_PACKAGE).apply {
                                                            setDataAndType(androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", r.verifiedFile), "application/vnd.android.package-archive")
                                                            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                        runCatching { context.startActivity(install) }
                                                    }
                                                }, modifier = Modifier.fillMaxWidth()) {
                                                    Text(if (canInstall) "Continue to Android installer" else "Allow installs in Android settings")
                                                }
                                                Text("Android will ask you to confirm installation. This does not enable the APK inside NimiVue.")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    Text("Nimi Engine", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    Text("Play a video you own or are authorized to access. Playback stops when the player is backgrounded.")
                    Button(
                        onClick = { videoPicker.launch(arrayOf("video/*")) },
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    ) { Text("Choose local video") }
                }
                3 -> {
                    var useRemote by rememberSaveable { mutableStateOf(false) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !useRemote, onClick = { useRemote = false; model.stopRemote() },
                            label = { Text("Local") })
                        FilterChip(selected = useRemote, onClick = { useRemote = true },
                            label = { Text("HTTPS catalog") })
                    }
                    if (useRemote) {
                        RemoteCatalogPanel(model, Modifier.weight(1f), onChooseLocal = { videoPicker.launch(arrayOf("video/*")) })
                    } else {
                        var query by rememberSaveable { mutableStateOf("") }
                        var expandedId by rememberSaveable { mutableStateOf<String?>(null) }
                        Text("Browse local catalog", style = MaterialTheme.typography.titleLarge)
                        Text("Import metadata from a catalog you own. Choose a local video for any episode.")
                        Button(onClick = { catalogPicker.launch(arrayOf("application/json", "text/plain")) },
                            enabled = catalogState !is CatalogState.Loading,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text("Import JSON catalog")
                        }
                        when (val state = catalogState) {
                            CatalogState.Empty -> Text("No catalog imported")
                            CatalogState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                            is CatalogState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
                            is CatalogState.Ready -> {
                                OutlinedTextField(query, { query = it.take(200) },
                                    label = { Text("Search titles") }, singleLine = true,
                                    modifier = Modifier.fillMaxWidth())
                                val titles = remember(state, query) { state.catalog.search(query).animes }
                                Text("${titles.size} titles")
                                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                                LazyColumn(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(titles, key = { it.url }) { anime ->
                                        ElevatedCard(Modifier.fillMaxWidth()) {
                                            Column(Modifier.padding(12.dp)) {
                                                Text(anime.title, style = MaterialTheme.typography.titleMedium)
                                                anime.description?.let { Text(it) }
                                                Row {
                                                    TextButton(onClick = { expandedId = if (expandedId == anime.url) null else anime.url }) {
                                                        Text(if (expandedId == anime.url) "Hide episodes" else "Episodes")
                                                    }
                                                    TextButton(onClick = { model.add(anime.title) }) { Text("Add to library") }
                                                }
                                                if (expandedId == anime.url) {
                                                    val episodes = remember(state, anime.url) { state.catalog.episodes(anime.url) }
                                                    Text("${episodes.size} episodes")
                                                    episodes.take(50).forEach { episode ->
                                                        Text(episode.name)
                                                        TextButton(onClick = { videoPicker.launch(arrayOf("video/*")) }) { Text("Choose local video") }
                                                    }
                                                    if (episodes.size > 50) Text("First 50 shown")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    Text("Settings", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    Text("Development build 0.1.0-alpha11")
                    Text("Local library · verified extension APK install handoff")
                    Spacer(Modifier.height(12.dp))
                    Text("Local playback, authorized direct HTTPS MP4 playback and catalog browsing. External extension execution, HLS/DASH and account sync are not enabled.")
                }
            }
        }
    }
}

@Composable
private fun RepositoryPanel(model: NextViewModel) {
    val state by model.repoReview.collectAsStateWithLifecycle()
    val saved by model.savedRepos.collectAsStateWithLifecycle()
    var url by rememberSaveable { mutableStateOf("") }
    var fingerprint by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Extension repositories", style = MaterialTheme.typography.titleLarge)
        Text("Review a direct HTTPS index URL and a signer fingerprint obtained separately from its publisher.")
        OutlinedTextField(url, { url = it.take(2048) }, label = { Text("repo.json or index.pb URL") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(fingerprint, { fingerprint = it.take(191) }, label = { Text("Expected SHA-256 signer fingerprint") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Button(onClick = { model.previewRepository(url, fingerprint) },
            enabled = url.isNotBlank() && fingerprint.isNotBlank() && state !is RepositoryReview.Loading,
            modifier = Modifier.fillMaxWidth()) { Text("Review repository") }
        saved.forEach { repo ->
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(repo.name, style = MaterialTheme.typography.titleMedium)
                    Text(repo.url, style = MaterialTheme.typography.bodySmall)
                    Row {
                        TextButton(enabled = state !is RepositoryReview.Loading, onClick = {
                            url = repo.url; fingerprint = repo.fingerprint
                            model.previewRepository(repo.url, repo.fingerprint)
                        }) { Text("Refresh") }
                        TextButton(onClick = { model.removeRepository(repo.url) }) { Text("Remove") }
                    }
                }
            }
        }
        when (val review = state) {
            RepositoryReview.Empty -> Unit
            RepositoryReview.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
            is RepositoryReview.Error -> Text(review.message, color = MaterialTheme.colorScheme.error)
            is RepositoryReview.Ready -> {
                val preview = review.preview
                Text(preview.name, style = MaterialTheme.typography.titleMedium)
                Text("Claimed fingerprint matches the supplied pin. Review a local APK below to verify its signature.")
                Text("${preview.entries.size} metadata entries · no installation or execution")
                Button(onClick = { model.saveRepository(preview) },
                    enabled = saved.none { it.url == preview.url && it.fingerprint == preview.claimedFingerprint } &&
                        (saved.size < 20 || saved.any { it.url == preview.url })) { Text("Save repository") }
                OutlinedTextField(query, { query = it.take(200) }, label = { Text("Search extension metadata") },
                    modifier = Modifier.fillMaxWidth(), singleLine = true)
                val visible = remember(preview, query) { preview.entries.filter {
                    it.name.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
                } }
                visible.take(25).forEach { item ->
                    Text("${item.name} · ${item.versionName}", style = MaterialTheme.typography.bodyMedium)
                    Text(item.packageName, style = MaterialTheme.typography.bodySmall)
                }
                Text("Showing ${minOf(visible.size, 25)} of ${visible.size} matches")
            }
        }
    }
}

@Composable
private fun RemoteCatalogPanel(model: NextViewModel, modifier: Modifier = Modifier, onChooseLocal: () -> Unit) {
    val state by model.remote.collectAsStateWithLifecycle()
    val detail by model.remoteDetails.collectAsStateWithLifecycle()
    val saved by model.savedCatalog.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingVideo by remember { mutableStateOf<CatalogVideoTarget?>(null) }
    pendingVideo?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingVideo = null },
            title = { Text("Open catalog video?") },
            text = { Text("Play only media you own or are authorized to access. This uses mobile data or Wi-Fi and opens the catalog’s direct MP4 endpoint: ${target.url}") },
            confirmButton = { TextButton(onClick = {
                pendingVideo = null
                context.startActivity(LocalPlayerActivity.remoteIntent(context, target))
            }) { Text("Open player") } },
            dismissButton = { TextButton(onClick = { pendingVideo = null }) { Text("Cancel") } },
        )
    }
    var base by rememberSaveable { mutableStateOf(saved?.baseUrl ?: "") }
    var formatName by rememberSaveable { mutableStateOf(saved?.format?.name ?: CatalogFormat.JSON.name) }
    var query by rememberSaveable { mutableStateOf("") }
    LazyColumn(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Browse HTTPS catalog", style = MaterialTheme.typography.titleLarge)
            Text("Enter the HTTPS directory of a compatible metadata catalog you own or are authorized to use. Searches are sent to that server.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CatalogFormat.entries.forEach { option ->
                    FilterChip(selected = formatName == option.name,
                        onClick = { if (formatName != option.name) { formatName = option.name; model.stopRemote() } },
                        label = { Text(option.name) })
                }
            }
            Text("Choose the catalog’s metadata format. HTML uses NimiVue’s structured catalog protocol.")
            saved?.let {
                Text("Saved: ${it.baseUrl} (${it.format.name})", style = MaterialTheme.typography.bodySmall)
                Row {
                    TextButton(onClick = { base = it.baseUrl; formatName = it.format.name; model.stopRemote() }) { Text("Use saved") }
                    TextButton(onClick = model::forgetRemoteCatalog) { Text("Forget saved") }
                }
            }
            OutlinedTextField(base, { base = it.take(2048) }, label = { Text("Catalog base URL ending in /") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(query, { query = it.take(200) }, label = { Text("Search titles (optional)") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { model.searchRemote(base, query, CatalogFormat.valueOf(formatName)) },
                    enabled = base.isNotBlank() && state !is RemoteCatalogState.Loading) {
                    Text(if (query.isBlank()) "Browse" else "Search")
                }
                TextButton(onClick = model::stopRemote, enabled = state !is RemoteCatalogState.Empty) { Text("Clear") }
            }
        }
        when (val current = state) {
            RemoteCatalogState.Empty -> Unit
            RemoteCatalogState.Loading -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            is RemoteCatalogState.Error -> item { Text(current.message, color = MaterialTheme.colorScheme.error) }
            is RemoteCatalogState.Ready -> {
                item {
                    Text("${current.profile.format.name} · Page ${current.page} · ${current.result.animes.size} titles")
                    TextButton(onClick = model::saveRemoteCatalog, enabled = saved != current.profile) {
                        Text(if (saved == current.profile) "Catalog saved" else "Save catalog")
                    }
                    Row {
                        TextButton(onClick = { model.remotePage(-1) }, enabled = current.page > 1) { Text("Previous") }
                        TextButton(onClick = { model.remotePage(1) },
                            enabled = current.result.hasNextPage && current.page < 100) { Text("Next") }
                    }
                }
                items(current.result.animes, key = { it.url }) { anime ->
                    ElevatedCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text(anime.title, style = MaterialTheme.typography.titleMedium)
                            anime.description?.let { Text(it) }
                            Row {
                                TextButton(onClick = { model.remoteDetails(anime) }) { Text("Details & episodes") }
                                TextButton(onClick = { model.add(anime.title) }) { Text("Add to library") }
                            }
                            when (val info = detail) {
                                RemoteDetailsState.Empty -> Unit
                                is RemoteDetailsState.Loading -> if (info.id == anime.url) LinearProgressIndicator(Modifier.fillMaxWidth()) else Unit
                                is RemoteDetailsState.Error -> if (info.id == anime.url) Text("Unable to load details or episodes.") else Unit
                                is RemoteDetailsState.Ready -> if (info.id == anime.url) {
                                    info.result.anime.description?.let { Text(it) }
                                    Text("${info.result.episodes.size} episodes")
                                    info.result.episodes.take(50).forEach { episode ->
                                        Text(episode.name)
                                        val video = CatalogVideoTarget.advertised(current.profile, info.result.anime, episode)
                                        Row {
                                            if (video != null) {
                                                TextButton(onClick = { pendingVideo = video }) { Text("Play MP4") }
                                            }
                                            TextButton(onClick = onChooseLocal) { Text("Choose local video") }
                                        }
                                    }
                                    if (info.result.episodes.size > 50) Text("First 50 shown")
                                } else Unit
                            }
                        }
                    }
                }
            }
        }
    }
}
