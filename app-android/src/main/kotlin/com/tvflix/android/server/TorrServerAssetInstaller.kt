package com.tvflix.android.server

import android.content.Context
import android.os.Build
import java.io.File

internal object TorrServerAssets {
    fun select(supportedAbis: List<String>): String {
        val binary = supportedAbis.firstNotNullOfOrNull { abi ->
            when (abi) {
                "arm64-v8a" -> "arm64"
                "armeabi-v7a" -> "arm7"
                else -> null
            }
        }
        requireNotNull(binary) { "TorrServe MatriX.145 supports only arm64-v8a and armeabi-v7a" }
        return "torrserver/torrserver-$binary"
    }
}

class TorrServerAssetInstaller(context: Context) {
    private val appContext = context.applicationContext
    private val installDir = File(appContext.filesDir, "torrserver/MatriX.145")

    @Synchronized
    fun install(): File {
        val target = File(installDir, "torrserver")
        if (target.isFile && target.length() > 0 && target.canExecute()) return target

        check(installDir.isDirectory || installDir.mkdirs()) { "Cannot create $installDir" }
        val asset = TorrServerAssets.select(Build.SUPPORTED_ABIS.toList())
        val temporary = File.createTempFile("torrserver-", ".tmp", installDir)
        try {
            appContext.assets.open(asset).use { input ->
                temporary.outputStream().use { output -> input.copyTo(output) }
            }
            check(temporary.length() > 0) { "Packed TorrServe binary is empty: $asset" }
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                temporary.delete()
            }
            check(target.setExecutable(true, false) || target.canExecute()) {
                "Cannot make TorrServe executable: $target"
            }
            return target
        } finally {
            temporary.delete()
        }
    }
}
