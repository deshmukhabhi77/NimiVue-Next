package com.dhiyugata.nimivue.next.compat

import com.dhiyugata.nimivue.next.source.LocalCatalog
import eu.kanade.tachiyomi.animesource.AnimeSource

/** Registry for compiled first-party sources only; never accepts APK paths or class names. */
class BuiltInSourceHost private constructor(sources: List<AnimeSource>) {
    private val byId = sources.associateBy { it.id }.also {
        require(it.size == sources.size) { "Duplicate source ID" }
        require(it.keys.all { id -> id > 0 }) { "Invalid source ID" }
    }

    fun source(id: Long): AnimeSource? = byId[id]

    companion object {
        const val LOCAL_ID = 901L
        fun remote(base: String): HttpCatalogSource {
            val source = HttpCatalogSource(base)
            val host = BuiltInSourceHost(listOf(source))
            return checkNotNull(host.source(source.id) as? HttpCatalogSource)
        }

        fun local(catalog: LocalCatalog): LocalCatalogueSource {
            val host = BuiltInSourceHost(LocalCatalogueFactory(catalog).createSources())
            return checkNotNull(host.source(LOCAL_ID) as? LocalCatalogueSource)
        }
    }
}
