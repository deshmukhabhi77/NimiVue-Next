@file:Suppress("PropertyName")
package eu.kanade.tachiyomi.animesource.model

import kotlinx.serialization.json.JsonObject
import java.io.Serializable

// Independently implemented model using the reference API signatures.
interface SAnime : Serializable {
    var url: String
    var title: String
    var thumbnail_url: String?
    var background_url: String?
    var artist: String?
    var author: String?
    var status: Int
    var description: String?
    var genre: String?
    var update_strategy: AnimeUpdateStrategy
    var fetch_type: FetchType
    var season_number: Double
    var initialized: Boolean
    var memo: JsonObject

    fun getGenres(): List<String>? = genre?.takeUnless(String::isBlank)?.split(',')
        ?.map(String::trim)?.filter(String::isNotEmpty)?.distinct()

    fun copy(): SAnime {
        val result = SAnimeImpl()
        result.url = url
        result.title = title
        result.thumbnail_url = thumbnail_url
        result.background_url = background_url
        result.artist = artist
        result.author = author
        result.status = status
        result.description = description
        result.genre = genre
        result.update_strategy = update_strategy
        result.fetch_type = fetch_type
        result.season_number = season_number
        result.initialized = initialized
        result.memo = memo
        return result
    }

    companion object {
        const val UNKNOWN = 0
        const val ONGOING = 1
        const val COMPLETED = 2
        const val LICENSED = 3
        const val PUBLISHING_FINISHED = 4
        const val CANCELLED = 5
        const val ON_HIATUS = 6
        const val UPCOMING = 7
        fun create(): SAnime = SAnimeImpl()
    }
}
