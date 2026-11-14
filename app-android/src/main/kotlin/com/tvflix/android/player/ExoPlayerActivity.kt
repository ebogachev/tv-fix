package com.tvflix.android.player

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.lang.ref.WeakReference

@UnstableApi
class ExoPlayerActivity : ComponentActivity() {
    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = intent.getStringExtra(EXTRA_TITLE) ?: getString(android.R.string.unknownName)
        val streamUrl = requireNotNull(intent.getStringExtra(EXTRA_STREAM_URL))
        player = ExoPlayer.Builder(this).build().also { exoPlayer ->
            exoPlayer.setMediaItem(MediaItem.fromUri(streamUrl))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
        }
        setContentView(PlayerView(this).apply {
            player = this@ExoPlayerActivity.player
            useController = true
        })
        activeActivity = WeakReference(this)
    }

    override fun onDestroy() {
        player?.release()
        player = null
        if (activeActivity?.get() == this) activeActivity = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_STREAM_URL = "stream_url"
        private const val EXTRA_TITLE = "title"
        private var activeActivity: WeakReference<ExoPlayerActivity>? = null

        fun start(context: Context, streamUrl: String, title: String) {
            context.startActivity(
                Intent(context, ExoPlayerActivity::class.java).apply {
                    putExtra(EXTRA_STREAM_URL, streamUrl)
                    putExtra(EXTRA_TITLE, title)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }

        fun stopPlayback() {
            activeActivity?.get()?.finish()
        }
    }
}
