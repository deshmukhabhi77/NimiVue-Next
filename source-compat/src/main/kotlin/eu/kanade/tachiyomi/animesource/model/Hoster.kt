package eu.kanade.tachiyomi.animesource.model
import kotlinx.serialization.json.JsonObject

open class Hoster(
    val hosterUrl: String = "",
    val hosterName: String = "",
    val videoList: List<Video>? = null,
    val internalData: String = "",
    val lazy: Boolean = false,
    val memo: JsonObject = JsonObject(emptyMap()),
) {
    @Transient @Volatile var status = State.IDLE
    enum class State { IDLE, LOADING, READY, ERROR }
    constructor(hosterUrl: String = "", hosterName: String = "", videoList: List<Video>? = null,
        internalData: String = "", lazy: Boolean = false) :
        this(hosterUrl, hosterName, videoList, internalData, lazy, JsonObject(emptyMap()))
    fun copy(hosterUrl: String = this.hosterUrl, hosterName: String = this.hosterName,
        videoList: List<Video>? = this.videoList, internalData: String = this.internalData,
        lazy: Boolean = this.lazy, memo: JsonObject = this.memo): Hoster =
        Hoster(hosterUrl, hosterName, videoList, internalData, lazy, memo)
    companion object {
        const val NO_HOSTER_LIST = "no_hoster_list"
        fun List<Video>.toHosterList(): List<Hoster> =
            listOf(Hoster(hosterName = NO_HOSTER_LIST, videoList = this, memo = JsonObject(emptyMap())))
    }
}
