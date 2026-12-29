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
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import com.dhiyugata.nimivue.next.network.CatalogVideoTarget
import com.dhiyugata.nimivue.next.network.ScopedMediaNetwork
import androidx.media3.ui.PlayerView

/**
 * Foreground-only local and explicitly authorized direct MP4 player. All player state belongs to the activity's main thread.
 * It deliberately does not enable background playback, PiP, wake locks or unrestricted streaming.
 */
@OptIn(UnstableApi::class)
class LocalPlayerActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var message: TextView
    private var checkpoint = PlaybackCheckpoint()
    private var localUri: Uri? = null
    private var remoteTarget: CatalogVideoTarget? = null
    private var mediaNetwork: ScopedMediaNetwork? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        localUri = intent.data?.takeIf { it.scheme == "content" }
        if (localUri == null && intent.data == null) {
            remoteTarget = runCatching {
                CatalogVideoTarget.create(
                    requireNotNull(intent.getStringExtra(KEY_BASE)),
                    requireNotNull(intent.getStringExtra(KEY_TITLE)),
                    requireNotNull(intent.getStringExtra(KEY_EPISODE)),
                )
            }.getOrNull()
        }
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
        val uri = localUri
        val target = remoteTarget
        if (uri == null && target == null) {
            message.visibility = View.VISIBLE
            return
        }
        message.visibility = View.GONE
        try {
            val engine = ExoPlayer.Builder(this)
                .setLoadControl(DefaultLoadControl.Builder()
                    .setBufferDurationsMs(5000, 15000, 1000, 2000).build())
                .build()
            player = engine
            engine.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    // Defer release until the listener callback has returned.
                    playerView.post {
                        if (player === engine) {
                            releasePlayer()
                            message.visibility = View.VISIBLE
                        }
                    }
                }
            })
            playerView.player = engine
            engine.playWhenReady = checkpoint.resumeAutomatically
            if (target != null) {
                val network = ScopedMediaNetwork(target).also { mediaNetwork = it }
                val dataSource = OkHttpDataSource.Factory(network.calls)
                val extractors = ExtractorsFactory { arrayOf(Mp4Extractor(), FragmentedMp4Extractor()) }
                val media = ProgressiveMediaSource.Factory(dataSource, extractors)
                    .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(0))
                    .createMediaSource(MediaItem.fromUri(target.url.toString()))
                engine.setMediaSource(media, checkpoint.positionMs)
                // Keep the remote player idle until the user presses Play. On resume,
                // this avoids restarting network I/O or decoders automatically.
                playerView.showController()
            } else {
                engine.setMediaItem(MediaItem.fromUri(requireNotNull(uri)), checkpoint.positionMs)
                engine.prepare()
            }
        } catch (_: Exception) {
            releasePlayer()
            message.visibility = View.VISIBLE
        }
    }

    private fun releasePlayer() {
        val engine = player
        player = null
        mediaNetwork?.close()
        mediaNetwork = null
        if (engine == null) return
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
        private const val KEY_BASE = "catalog_base"
        private const val KEY_TITLE = "catalog_title_id"
        private const val KEY_EPISODE = "catalog_episode_id"

        fun remoteIntent(context: Context, target: CatalogVideoTarget): Intent =
            Intent(context, LocalPlayerActivity::class.java)
                .putExtra(KEY_BASE, target.baseUrl)
                .putExtra(KEY_TITLE, target.titleId)
                .putExtra(KEY_EPISODE, target.episodeId)
        fun intent(context: Context, uri: Uri): Intent =
            Intent(context, LocalPlayerActivity::class.java).setData(uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
