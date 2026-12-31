package com.dhiyugata.nimivue.next.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dhiyugata.nimivue.next.data.LibraryDatabase
import com.dhiyugata.nimivue.next.data.LibraryItem
import com.dhiyugata.nimivue.next.extensions.ArchiveInspector
import com.dhiyugata.nimivue.next.extensions.ArchiveReport
import com.dhiyugata.nimivue.next.source.LocalCatalog
import com.dhiyugata.nimivue.next.compat.LocalCatalogueSource
import com.dhiyugata.nimivue.next.compat.BuiltInSourceHost
import com.dhiyugata.nimivue.next.compat.CatalogFormat
import com.dhiyugata.nimivue.next.compat.CatalogProfile
import eu.kanade.tachiyomi.animesource.online.AnimeHttpSource
import eu.kanade.tachiyomi.animesource.model.AnimeFilterList
import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SAnimeEpisodeUpdate
import kotlinx.coroutines.Job
import com.dhiyugata.nimivue.next.network.RepositoryIndex
import com.dhiyugata.nimivue.next.network.RepositoryPreview
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NextViewModel(app: Application) : AndroidViewModel(app) {
    private val dao = LibraryDatabase.get(app).library()
    private val inspector = ArchiveInspector(app)
    val library = dao.observe().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val _inspection = MutableStateFlow<Inspection>(Inspection.Idle)
    val inspection = _inspection.asStateFlow()
    private val _libraryError = MutableStateFlow<String?>(null)
    val libraryError = _libraryError.asStateFlow()

    private val _catalog = MutableStateFlow<CatalogState>(CatalogState.Empty)
    val catalog = _catalog.asStateFlow()

    private val _remote = MutableStateFlow<RemoteCatalogState>(RemoteCatalogState.Empty)
    val remote = _remote.asStateFlow()
    private val _remoteDetails = MutableStateFlow<RemoteDetailsState>(RemoteDetailsState.Empty)
    val remoteDetails = _remoteDetails.asStateFlow()
    private var remoteJob: Job? = null
    private var detailsJob: Job? = null

    private val catalogPrefs = app.getSharedPreferences("first_party_catalog_profile", 0)
    private val _savedCatalog = MutableStateFlow(readCatalogProfile())
    val savedCatalog = _savedCatalog.asStateFlow()

    private fun readCatalogProfile(): CatalogProfile? = runCatching {
        val base = catalogPrefs.getString("base", null) ?: return null
        val format = CatalogFormat.valueOf(catalogPrefs.getString("format", "") ?: "")
        CatalogProfile.create(base, format)
    }.getOrNull()

    fun saveRemoteCatalog() {
        val current = _remote.value as? RemoteCatalogState.Ready ?: return
        val profile = current.profile
        catalogPrefs.edit().putString("base", profile.baseUrl).putString("format", profile.format.name).apply()
        _savedCatalog.value = profile
    }

    fun forgetRemoteCatalog() {
        catalogPrefs.edit().remove("base").remove("format").apply()
        _savedCatalog.value = null
    }

    fun searchRemote(base: String, query: String, format: CatalogFormat) {
        try {
            val profile = CatalogProfile.create(base, format)
            loadRemote(BuiltInSourceHost.remote(profile), profile, query.trim(), 1)
        } catch (_: IllegalArgumentException) {
            stopRemote()
            _remote.value = RemoteCatalogState.Error("Use a public HTTPS catalog directory ending in /.")
        }
    }

    fun remotePage(delta: Int) {
        val current = _remote.value as? RemoteCatalogState.Ready ?: return
        if (delta !in listOf(-1, 1) || (delta == 1 && !current.result.hasNextPage)) return
        val next = current.page + delta
        if (next in 1..100) loadRemote(current.source, current.profile, current.query, next)
    }

    private fun loadRemote(source: AnimeHttpSource, profile: CatalogProfile, query: String, page: Int) {
        stopRemote()
        _remote.value = RemoteCatalogState.Loading
        remoteJob = viewModelScope.launch {
            try {
                val result = if (query.isBlank()) source.getPopularAnime(page)
                else source.getSearchAnime(page, query, AnimeFilterList())
                _remote.value = RemoteCatalogState.Ready(source, profile, query, page, result)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                _remote.value = RemoteCatalogState.Error("Catalog request failed. Check the URL, format and connection.")
            }
        }
    }

    fun stopRemote() {
        remoteJob?.cancel()
        detailsJob?.cancel()
        _remote.value = RemoteCatalogState.Empty
        _remoteDetails.value = RemoteDetailsState.Empty
    }

    fun remoteDetails(anime: SAnime) {
        val current = _remote.value as? RemoteCatalogState.Ready ?: return
        if (current.result.animes.none { it.url == anime.url }) return
        detailsJob?.cancel()
        _remoteDetails.value = RemoteDetailsState.Loading(anime.url)
        detailsJob = viewModelScope.launch {
            try {
                val value = current.source.getAnimeEpisodeUpdate(anime, emptyList(), true, true)
                _remoteDetails.value = RemoteDetailsState.Ready(anime.url, value)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                _remoteDetails.value = RemoteDetailsState.Error(anime.url)
            }
        }
    }

    private val repoIndex = RepositoryIndex()
    private val repoPrefs = app.getSharedPreferences("repository_metadata", 0)
    private val _repoReview = MutableStateFlow<RepositoryReview>(RepositoryReview.Empty)
    val repoReview = _repoReview.asStateFlow()
    private val _savedRepos = MutableStateFlow(readSavedRepositories())
    val savedRepos = _savedRepos.asStateFlow()

    private fun readSavedRepositories(): List<SavedRepository> = runCatching {
        val array = JSONArray(repoPrefs.getString("items", "[]") ?: "[]")
        (0 until minOf(array.length(), 20)).map {
            val obj = array.getJSONObject(it)
            SavedRepository(obj.getString("url"), obj.getString("name"), obj.getString("fingerprint"))
        }
    }.getOrDefault(emptyList())

    private fun storeRepositories(items: List<SavedRepository>) {
        val array = JSONArray()
        items.forEach { info ->
            array.put(JSONObject().put("url", info.url).put("name", info.name).put("fingerprint", info.fingerprint))
        }
        repoPrefs.edit().putString("items", array.toString()).apply()
        _savedRepos.value = items
    }

    fun previewRepository(url: String, fingerprint: String) {
        if (_repoReview.value is RepositoryReview.Loading) return
        _repoReview.value = RepositoryReview.Loading
        viewModelScope.launch {
            try { _repoReview.value = RepositoryReview.Ready(repoIndex.preview(url.trim(), fingerprint)) }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { _repoReview.value = RepositoryReview.Error(
                "Preview failed. Check the direct HTTPS index URL, expected signer fingerprint, format and connection.") }
        }
    }

    fun saveRepository(preview: RepositoryPreview) {
        if ((_repoReview.value as? RepositoryReview.Ready)?.preview != preview) return
        val current = _savedRepos.value.filterNot { it.url == preview.url }
        if (current.size >= 20) return
        storeRepositories(current + SavedRepository(preview.url, preview.name, preview.claimedFingerprint))
    }

    fun removeRepository(url: String) {
        storeRepositories(_savedRepos.value.filterNot { it.url == url })
        if ((_repoReview.value as? RepositoryReview.Ready)?.preview?.url == url) {
            _repoReview.value = RepositoryReview.Empty
        }
    }

    fun importCatalog(uri: Uri) {
        if (_catalog.value is CatalogState.Loading) return
        _catalog.value = CatalogState.Loading
        viewModelScope.launch {
            try {
                val parsed = withContext(Dispatchers.IO) {
                    require(uri.scheme == "content")
                    val resolver = getApplication<Application>().contentResolver
                    val input = requireNotNull(resolver.openInputStream(uri))
                    val bytes = input.use { stream ->
                        val buffer = ByteArray(8192)
                        val output = ByteArrayOutputStream()
                        while (true) {
                            val count = stream.read(buffer)
                            if (count < 0) break
                            require(output.size() + count <= 256 * 1024)
                            output.write(buffer, 0, count)
                        }
                        output.toByteArray()
                    }
                    LocalCatalog.parse(bytes.toString(Charsets.UTF_8))
                }
                _catalog.value = CatalogState.Ready(BuiltInSourceHost.local(parsed))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _catalog.value = CatalogState.Error("Invalid catalog. Choose a version 1 JSON document under 256 KiB.")
            }
        }
    }

    fun add(title: String) {
        val clean = title.trim()
        if (clean.isEmpty() || clean.length > 200) return
        modify { dao.add(LibraryItem(title = clean)) }
    }
    fun toggle(item: LibraryItem) = modify { dao.mark(item.id, !item.watched) }
    fun remove(item: LibraryItem) = modify { dao.remove(item.id) }
    private fun modify(action: suspend () -> Unit) {
        viewModelScope.launch {
            try { action(); _libraryError.value = null }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { _libraryError.value = "Unable to update library." }
        }
    }
    fun inspect(uri: Uri) {
        if (_inspection.value is Inspection.Loading) return
        _inspection.value = Inspection.Loading
        viewModelScope.launch {
            try { _inspection.value = Inspection.Done(inspector.inspect(uri), uri) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { _inspection.value = Inspection.Error("Unable to inspect this APK.") }
        }
    }
}
sealed interface Inspection {
    data object Idle : Inspection
    data object Loading : Inspection
    data class Done(val result: ArchiveReport, val uri: Uri) : Inspection
    data class Error(val message: String) : Inspection
}

sealed interface CatalogState {
    data object Empty : CatalogState
    data object Loading : CatalogState
    data class Ready(val catalog: LocalCatalogueSource) : CatalogState
    data class Error(val message: String) : CatalogState
}

data class SavedRepository(val url: String, val name: String, val fingerprint: String)
sealed interface RepositoryReview {
    data object Empty : RepositoryReview
    data object Loading : RepositoryReview
    data class Ready(val preview: RepositoryPreview) : RepositoryReview
    data class Error(val message: String) : RepositoryReview
}

sealed interface RemoteCatalogState {
    data object Empty : RemoteCatalogState
    data object Loading : RemoteCatalogState
    data class Ready(val source: AnimeHttpSource, val profile: CatalogProfile, val query: String, val page: Int,
        val result: AnimesPage) : RemoteCatalogState
    data class Error(val message: String) : RemoteCatalogState
}

sealed interface RemoteDetailsState {
    data object Empty : RemoteDetailsState
    data class Loading(val id: String) : RemoteDetailsState
    data class Ready(val id: String, val result: SAnimeEpisodeUpdate) : RemoteDetailsState
    data class Error(val id: String) : RemoteDetailsState
}
