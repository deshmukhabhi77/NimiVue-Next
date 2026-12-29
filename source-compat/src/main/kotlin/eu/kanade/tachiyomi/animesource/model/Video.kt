package eu.kanade.tachiyomi.animesource.model

import android.net.Uri
import kotlinx.serialization.json.JsonObject
import okhttp3.Headers

data class Track(val url: String, val lang: String)
enum class ChapterType { Opening, Ending, Recap, MixedOp, Other }
data class TimeStamp(val start: Double, val end: Double, val name: String, val type: ChapterType = ChapterType.Other)

/** Metadata only. Command arguments are retained for ABI shape, never interpreted by the host. */
data class Video(
    var videoUrl: String = "",
    val videoTitle: String = "",
    val resolution: Int? = null,
    val bitrate: Int? = null,
    val headers: Headers? = null,
    val preferred: Boolean = false,
    val subtitleTracks: List<Track> = emptyList(),
    val audioTracks: List<Track> = emptyList(),
    val timestamps: List<TimeStamp> = emptyList(),
    val mpvArgs: List<Pair<String, String>> = emptyList(),
    val ffmpegStreamArgs: List<Pair<String, String>> = emptyList(),
    val ffmpegVideoArgs: List<Pair<String, String>> = emptyList(),
    val internalData: String = "",
    val initialized: Boolean = false,
    val memo: JsonObject = JsonObject(emptyMap()),
) {
    private var pageUrl = ""
    @Deprecated("Use videoTitle")
    val quality: String get() = videoTitle
    val url: String get() = pageUrl
    @Transient @Volatile var status = State.QUEUE
    enum class State { QUEUE, LOAD_VIDEO, READY, ERROR }

    constructor(url: String, quality: String, videoUrl: String?, headers: Headers? = null,
                subtitleTracks: List<Track> = emptyList(), audioTracks: List<Track> = emptyList()) :
        this(videoUrl = videoUrl ?: "null", videoTitle = quality, headers = headers,
             subtitleTracks = subtitleTracks, audioTracks = audioTracks) { pageUrl = url }

    @Suppress("UNUSED_PARAMETER")
    constructor(url: String, quality: String, videoUrl: String?, uri: Uri? = null, headers: Headers? = null) :
        this(url, quality, videoUrl, headers, emptyList(), emptyList())

    @Deprecated("Legacy ABI only", level = DeprecationLevel.HIDDEN)
    constructor(videoUrl: String = "", videoTitle: String = "", resolution: Int? = null,
        bitrate: Int? = null, headers: Headers? = null, preferred: Boolean = false,
        subtitleTracks: List<Track> = emptyList(), audioTracks: List<Track> = emptyList(),
        timestamps: List<TimeStamp> = emptyList(), mpvArgs: List<Pair<String, String>> = emptyList(),
        ffmpegStreamArgs: List<Pair<String, String>> = emptyList(), ffmpegVideoArgs: List<Pair<String, String>> = emptyList(),
        internalData: String = "", initialized: Boolean = false) :
        this(videoUrl, videoTitle, resolution, bitrate, headers, preferred, subtitleTracks, audioTracks,
            timestamps, mpvArgs, ffmpegStreamArgs, ffmpegVideoArgs, internalData, initialized, JsonObject(emptyMap()))

    @Deprecated("Legacy ABI only", level = DeprecationLevel.HIDDEN)
    fun copy(videoUrl: String = this.videoUrl, videoTitle: String = this.videoTitle,
        resolution: Int? = this.resolution, bitrate: Int? = this.bitrate, headers: Headers? = this.headers,
        preferred: Boolean = this.preferred, subtitleTracks: List<Track> = this.subtitleTracks,
        audioTracks: List<Track> = this.audioTracks, timestamps: List<TimeStamp> = this.timestamps,
        mpvArgs: List<Pair<String, String>> = this.mpvArgs, ffmpegStreamArgs: List<Pair<String, String>> = this.ffmpegStreamArgs,
        ffmpegVideoArgs: List<Pair<String, String>> = this.ffmpegVideoArgs, internalData: String = this.internalData,
        initialized: Boolean = this.initialized): Video =
        Video(videoUrl, videoTitle, resolution, bitrate, headers, preferred, subtitleTracks, audioTracks,
            timestamps, mpvArgs, ffmpegStreamArgs, ffmpegVideoArgs, internalData, initialized, JsonObject(emptyMap()))

    fun usesHttpServer(): Boolean = (listOf(videoUrl) + audioTracks.map { it.url } + subtitleTracks.map { it.url })
        .any { localMarker.containsMatchIn(it) }

    /** Pure string operation, no listener or socket is created. */
    fun copyHttpServer(port: Int): Video {
        require(port in 1..65535)
        fun replace(value: String) = localMarker.replace(value, "http://localhost:$port")
        return copy(videoUrl = replace(videoUrl), audioTracks = audioTracks.map { it.copy(url = replace(it.url)) },
            subtitleTracks = subtitleTracks.map { it.copy(url = replace(it.url)) }, memo = memo)
    }
    companion object {
        const val MPV_ARGS_TAG = "ANIYOMI_MPV_ARGS"
        private val localMarker = Regex("http://localhost:1(?![0-9])")
    }
}
