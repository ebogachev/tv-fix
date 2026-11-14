package com.tvflix.desktop

import com.tvflix.catalog.HttpRutorClient
import com.tvflix.catalog.RutorCatalogRepository
import com.tvflix.engine.TorrServeEngineRepository
import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.engine.EngineRepository
import com.tvflix.shared.mock.MockCatalogRepository
import com.tvflix.shared.mock.MockEngineRepository
import com.tvflix.shared.player.Player
import org.slf4j.LoggerFactory
import java.io.File

class DesktopDependencies(
    val catalogRepository: CatalogRepository,
    val engineRepository: EngineRepository,
    val player: Player,
    val usesMockRepositories: Boolean,
    val cacheDir: File = File(System.getProperty("user.home"), ".cache/tv-flix").apply { mkdirs() }
) : AutoCloseable {
    override fun close() {
        // PlaybackViewModel owns the coroutine used to stop the engine.
    }

    companion object {
        private val logger = LoggerFactory.getLogger(DesktopDependencies::class.java)

        fun create(): DesktopDependencies {
            val binaryPath = torrServerBinaryPath()
            val binary = binaryPath?.let(::File)
            return if (binary?.isFile == true && binary.canExecute()) {
                logger.info("Using Rutor catalog and TorrServe engine: {}", binary.absolutePath)
                DesktopDependencies(
                    catalogRepository = RutorCatalogRepository(HttpRutorClient()),
                    engineRepository = TorrServeEngineRepository(serverBinaryPath = binary.absolutePath),
                    player = ExternalProcessPlayer(),
                    usesMockRepositories = false
                )
            } else {
                logger.warn(
                    "TorrServe binary is unavailable; using mock catalog and engine. " +
                        "Set TVFLIX_TORRSERVER_BINARY or tvflix.torrserver.binary to an executable file."
                )
                DesktopDependencies(
                    catalogRepository = MockCatalogRepository(),
                    engineRepository = MockEngineRepository(),
                    player = ExternalProcessPlayer(),
                    usesMockRepositories = true
                )
            }
        }

        internal fun torrServerBinaryPath(): String? =
            System.getProperty("tvflix.torrserver.binary")?.takeIf { it.isNotBlank() }
                ?: System.getenv("TVFLIX_TORRSERVER_BINARY")?.takeIf { it.isNotBlank() }
    }
}
