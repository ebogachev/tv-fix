package com.tvflix.desktop

import java.io.File
import java.util.Locale

data class DesktopPaths(
    val cacheDir: File,
    val configDir: File,
    val logDir: File
) {
    fun ensureDirectories() {
        cacheDir.mkdirs()
        configDir.mkdirs()
        logDir.mkdirs()
    }

    companion object {
        fun current(): DesktopPaths = forOs(
            osName = System.getProperty("os.name"),
            userHome = System.getProperty("user.home"),
            appData = System.getenv("APPDATA"),
            localAppData = System.getenv("LOCALAPPDATA")
        )

        internal fun forOs(
            osName: String,
            userHome: String,
            appData: String?,
            localAppData: String?
        ): DesktopPaths {
            if (osName.lowercase(Locale.ROOT).contains("windows")) {
                val local = localAppData?.takeIf { it.isNotBlank() }
                    ?: File(userHome, "AppData/Local").path
                val roaming = appData?.takeIf { it.isNotBlank() }
                    ?: File(userHome, "AppData/Roaming").path
                return DesktopPaths(
                    cacheDir = File(local, "TV-Flix/Cache"),
                    configDir = File(roaming, "TV-Flix"),
                    logDir = File(local, "TV-Flix/Logs")
                )
            }
            val dataDir = File(userHome, ".cache/tv-flix")
            return DesktopPaths(
                cacheDir = dataDir,
                configDir = dataDir,
                logDir = File(dataDir, "logs")
            )
        }
    }
}
