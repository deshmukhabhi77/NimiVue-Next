package com.dhiyugata.nimivue.next.playback

/** Screen-off and background transitions never automatically restart playback. */
data class PlaybackCheckpoint(val positionMs: Long = 0) {
    fun captured(positionMs: Long): PlaybackCheckpoint =
        PlaybackCheckpoint(positionMs.coerceAtLeast(0))

    val resumeAutomatically: Boolean get() = false
}
