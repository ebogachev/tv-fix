package com.tvflix.android.server

import android.content.Context
import android.content.Intent
import android.os.Build
import com.tvflix.engine.EngineServerLifecycle

class AndroidTorrServerLifecycle(context: Context) : EngineServerLifecycle {
    private val appContext = context.applicationContext

    override fun start() {
        val intent = Intent(appContext, TorrServerService::class.java).apply {
            action = TorrServerService.ACTION_START
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.startForegroundService(intent)
        } else {
            appContext.startService(intent)
        }
    }

    override fun stop() {
        appContext.stopService(Intent(appContext, TorrServerService::class.java))
    }
}
