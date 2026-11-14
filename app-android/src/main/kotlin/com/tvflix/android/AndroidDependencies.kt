package com.tvflix.android

import android.content.Context
import com.tvflix.android.player.AndroidPlayer
import com.tvflix.android.server.AndroidTorrServerLifecycle
import com.tvflix.catalog.HttpRutorClient
import com.tvflix.catalog.RutorCatalogRepository
import com.tvflix.engine.TorrServeEngineRepository
import java.io.File

class AndroidDependencies(context: Context) {
    private val appContext = context.applicationContext
    val cacheDir: File = File(appContext.cacheDir, "torrserver").apply { mkdirs() }
    val catalogRepository = RutorCatalogRepository(HttpRutorClient())
    val engineRepository = TorrServeEngineRepository(
        serverLifecycle = AndroidTorrServerLifecycle(appContext)
    )
    val player = AndroidPlayer(appContext)
}
