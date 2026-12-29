package com.dhiyugata.nimivue.next.playback

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

/**
 * Foreground-only local player. All player state belongs to the activity's main thread.
 * It deliberately does not enable background playback, PiP, wake locks or network streaming.
 */
@OptIn(UnstableApi::class)
class LocalPlayerActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var message: TextView
    private var checkpoint = PlaybackCheckpoint()
    private var localUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        localUri = intent.data?.takeIf { it.scheme == "content" }
        checkpoint = checkpoint.captured(savedInstanceState?.getLong(KEY_POSITION) ?: 0L)
        playerView = PlayerView(this).apply {
            useController = true
            keepScreenOn = false
            setBackgroundColor(Color.BLACK)
        }
        message = TextView(this).apply {
            text = "Unable to open this video."
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setBackgroundColor(0xCC101522.toInt())
            visibility = View.GONE
            setPadding(24, 24, 24, 24)
        }
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(playerView, FrameLayout.LayoutParams(-1, -1))
            addView(message, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
            // Keep controls outside system bar/cutout insets on edge-to-edge devices.
            setOnApplyWindowInsetsListener { view, insets ->
                if (android.os.Build.VERSION.SDK_INT >= 30) {
                    val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars() or
                        android.view.WindowInsets.Type.displayCutout())
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                } else {
                    @Suppress("DEPRECATION")
                    view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                        insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
                }
                insets
            }
        }
        setContentView(root)
        root.requestApplyInsets()
    }

    override fun onResume() {
        super.onResume()
        initializePlayer()
    }

    private fun initializePlayer() {
        if (player != null) return
        val uri = localUri ?: run {
            message.visibility = View.VISIBLE
            return
        }
        message.visibility = View.GONE
        try {
            val engine = ExoPlayer.Builder(this).build()
            player = engine
            engine.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    message.visibility = View.VISIBLE
                }
            })
            playerView.player = engine
            engine.setMediaItem(MediaItem.fromUri(uri), checkpoint.positionMs)
            engine.playWhenReady = checkpoint.resumeAutomatically
            engine.prepare()
        } catch (_: Exception) {
            releasePlayer()
            message.visibility = View.VISIBLE
        }
    }

    private fun releasePlayer() {
        val engine = player ?: return
        player = null
        checkpoint = checkpoint.captured(engine.currentPosition)
        try {
            engine.pause()
        } finally {
            playerView.player = null
            engine.release()
        }
    }

    override fun onPause() {
        try {
            releasePlayer()
        } finally {
            super.onPause()
        }
    }

    override fun onStop() {
        try { releasePlayer() } finally { super.onStop() }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        val position = player?.currentPosition ?: checkpoint.positionMs
        outState.putLong(KEY_POSITION, position.coerceAtLeast(0))
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        try { releasePlayer() } finally { super.onDestroy() }
    }

    companion object {
        private const val KEY_POSITION = "local_playback_position"
        fun intent(context: Context, uri: Uri): Intent =
            Intent(context, LocalPlayerActivity::class.java).setData(uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
