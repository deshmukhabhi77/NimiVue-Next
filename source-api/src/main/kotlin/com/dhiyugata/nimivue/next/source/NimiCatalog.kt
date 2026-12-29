package com.dhiyugata.nimivue.next.source

import eu.kanade.tachiyomi.animesource.model.AnimesPage
import eu.kanade.tachiyomi.animesource.model.SAnime
import eu.kanade.tachiyomi.animesource.model.SEpisode
import kotlinx.serialization.json.*

/** Our own host contract. This is NOT the complete Aniyomi AnimeSource ABI. */
interface NimiCatalog {
    fun search(query: String): AnimesPage
    fun episodes(animeId: String): List<SEpisode>
}

/** Local catalog format v1: metadata only, no execution, network, or playback URLs. Optional MP4 availability is a boolean hint. */
class LocalCatalog private constructor(private val entries: List<Entry>) : NimiCatalog {
    private class Entry(val anime: SAnime, val episodes: List<SEpisode>)

    override fun search(query: String): AnimesPage = AnimesPage(
        entries.filter { it.anime.title.contains(query.trim(), ignoreCase = true) }
            .map { it.anime.copy() },
        false,
    )

    override fun episodes(animeId: String): List<SEpisode> =
        entries.firstOrNull { it.anime.url == animeId }?.episodes?.map { original ->
            SEpisode.create().apply { copyFrom(original) }
        }.orEmpty()

    companion object {
        private val identifier = Regex("[A-Za-z0-9_.-]{1,100}")
        fun parse(json: String): LocalCatalog {
            require(json.length <= 256 * 1024) { "Catalog too large" }
            val root = Json.parseToJsonElement(json).jsonObject
            require(root["version"]?.jsonPrimitive?.intOrNull == 1) { "Unsupported catalog version" }
            val items = root.getValue("titles").jsonArray
            require(items.size <= 300) { "Too many titles" }
            val seen = hashSetOf<String>()
            val entries = items.map { element ->
                val item = element.jsonObject
                val id = item.getValue("id").jsonPrimitive.content
                require(identifier.matches(id) && seen.add(id)) { "Invalid or duplicate title ID" }
                val anime = SAnime.create().apply {
                    url = id
                    title = item.getValue("title").jsonPrimitive.content.trim()
                    require(title.isNotEmpty() && title.length <= 200) { "Invalid title" }
                    description = item["description"]?.jsonPrimitive?.contentOrNull?.take(2000)
                }
                val list = item["episodes"]?.jsonArray.orEmpty()
                require(list.size <= 250) { "Too many episodes" }
                val episodeIds = hashSetOf<String>()
                val episodeModels = list.map { episodeElement ->
                    val episode = episodeElement.jsonObject
                    val key = episode.getValue("id").jsonPrimitive.content
                    require(identifier.matches(key) && episodeIds.add(key)) { "Invalid or duplicate episode ID" }
                    SEpisode.create().apply {
                        url = key
                        name = episode.getValue("name").jsonPrimitive.content.trim()
                        require(name.isNotEmpty() && name.length <= 200) { "Invalid episode name" }
                        episode_number = episode["number"]?.jsonPrimitive?.floatOrNull ?: -1f
                        require(episode_number.isFinite()) { "Invalid episode number" }
                        // This is availability metadata, never an executable URL.
                        val mp4 = episode["mp4"]?.jsonPrimitive?.let { requireNotNull(it.booleanOrNull) } ?: false
                        if (mp4) memo = JsonObject(mapOf("nimiDirectMp4" to JsonPrimitive(true)))
                    }
                }
                Entry(anime, episodeModels)
            }
            return LocalCatalog(entries)
        }
    }
}
