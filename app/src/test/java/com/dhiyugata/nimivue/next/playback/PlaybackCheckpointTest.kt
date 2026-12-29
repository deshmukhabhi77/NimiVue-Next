package com.dhiyugata.nimivue.next.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlaybackCheckpointTest {
    @Test fun storesPositionWithoutAutoplay() {
        val checkpoint = PlaybackCheckpoint().captured(12500)
        assertEquals(12500L, checkpoint.positionMs)
        assertFalse(checkpoint.resumeAutomatically)
    }
    @Test fun clampsInvalidPosition() {
        assertEquals(0L, PlaybackCheckpoint().captured(-1).positionMs)
    }
    @Test fun successivePausesKeepLatestPositionWithoutAutoplay() {
        val latest = PlaybackCheckpoint().captured(22000).captured(4000)
        assertEquals(4000L, latest.positionMs)
        assertFalse(latest.resumeAutomatically)
    }
}
