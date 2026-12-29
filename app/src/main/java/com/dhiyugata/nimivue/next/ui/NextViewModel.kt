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
                _catalog.value = CatalogState.Ready(LocalCatalogueSource(parsed))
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
            try { _inspection.value = Inspection.Done(inspector.inspect(uri)) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { _inspection.value = Inspection.Error("Unable to inspect this APK.") }
        }
    }
}
sealed interface Inspection {
    data object Idle : Inspection
    data object Loading : Inspection
    data class Done(val result: ArchiveReport) : Inspection
    data class Error(val message: String) : Inspection
}

sealed interface CatalogState {
    data object Empty : CatalogState
    data object Loading : CatalogState
    data class Ready(val catalog: LocalCatalogueSource) : CatalogState
    data class Error(val message: String) : CatalogState
}
