package com.tvflix.android.player

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.tvflix.shared.player.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AndroidPlayer(private val context: Context) : Player {
    override suspend fun play(streamUrl: String, title: String) {
        withContext(Dispatchers.Main.immediate) {
            val vlcIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(streamUrl), "video/*")
                setPackage("org.videolan.vlc")
                putExtra("title", title)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(vlcIntent)
            } catch (_: ActivityNotFoundException) {
                ExoPlayerActivity.start(context, streamUrl, title)
            }
        }
    }

    override suspend fun stop() {
        withContext(Dispatchers.Main.immediate) {
            ExoPlayerActivity.stopPlayback()
        }
    }
}
