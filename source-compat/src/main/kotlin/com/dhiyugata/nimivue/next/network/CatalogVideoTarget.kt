package com.dhiyugata.nimivue.next.network

import com.dhiyugata.nimivue.next.compat.CatalogProfile
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.HttpUrl

/** A fixed same-origin video route; no catalog-supplied URL, token, redirect, or playlist. */
class CatalogVideoTarget private constructor(
    val baseUrl: String,
    val titleId: String,
    val episodeId: String,
    val url: HttpUrl,
) {
    companion object {
        private val validId = Regex("[A-Za-z0-9_.-]{1,100}")

        fun advertised(profile: CatalogProfile, anime: SAnime, episode: SEpisode): CatalogVideoTarget? {
            if (episode.memo["nimiDirectMp4"] != JsonPrimitive(true)) return null
            return runCatching { create(profile.baseUrl, anime.url, episode.url) }.getOrNull()
        }

        /** Rebuild the fixed endpoint from the non-exported player activity's intent. */
        fun create(base: String, titleId: String, episodeId: String): CatalogVideoTarget {
            require(listOf(titleId, episodeId).all { validId.matches(it) && it !in listOf(".", "..") })
            val scope = SourceUrlPolicy.base(base)
            val url = scope.newBuilder().addPathSegment("titles").addPathSegment(titleId)
                .addPathSegment("episodes").addPathSegment(episodeId).addPathSegment("video.mp4").build()
            SourceUrlPolicy.validate(scope, url)
            return CatalogVideoTarget(scope.toString(), titleId, episodeId, url)
        }
    }
}
