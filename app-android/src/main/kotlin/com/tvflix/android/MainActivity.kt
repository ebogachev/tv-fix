package com.tvflix.android

import android.os.Bundle
import android.os.StatFs
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.tv.material3.MaterialTheme
import com.tvflix.android.player.AndroidPlayer
import com.tvflix.ui.TvFlixApp
import com.tvflix.ui.catalog.CatalogViewModel
import com.tvflix.ui.navigation.AppNavigationViewModel
import com.tvflix.ui.player.PlaybackViewModel
import com.tvflix.ui.settings.SettingsViewModel

class MainActivity : ComponentActivity() {
    private val navigationViewModel = AppNavigationViewModel()
    private val catalogViewModel = CatalogViewModel()
    private val settingsViewModel by lazy {
        SettingsViewModel(freeDiskBytes = StatFs(filesDir.absolutePath).availableBytes)
    }
    private val playbackViewModel by lazy {
        PlaybackViewModel(player = AndroidPlayer(applicationContext))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                TvFlixApp(
                    catalogViewModel = catalogViewModel,
                    navigationViewModel = navigationViewModel,
                    playbackViewModel = playbackViewModel,
                    settingsViewModel = settingsViewModel
                )
            }
        }
    }

    override fun onBackPressed() {
        if (!navigationViewModel.back()) super.onBackPressed()
    }

    override fun onDestroy() {
        playbackViewModel.close()
        catalogViewModel.close()
        super.onDestroy()
    }
}
