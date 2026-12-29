@file:Suppress("PropertyName")
package eu.kanade.tachiyomi.animesource.model

import kotlinx.serialization.json.JsonObject

class SAnimeImpl : SAnime {
    override lateinit var url: String
    override lateinit var title: String
    override var thumbnail_url: String? = null
    override var background_url: String? = null
    override var artist: String? = null
    override var author: String? = null
    override var status = SAnime.UNKNOWN
    override var description: String? = null
    override var genre: String? = null
    override var update_strategy = AnimeUpdateStrategy.ALWAYS_UPDATE
    override var fetch_type = FetchType.Episodes
    override var season_number = -1.0
    override var initialized = false
    override var memo = JsonObject(emptyMap())
}
