package com.tvflix.desktop

import com.tvflix.catalog.CatalogRepositories
import com.tvflix.catalog.RutorCatalogRepository
import com.tvflix.catalog.RutrackerCatalogRepository
import com.tvflix.catalog.SwitchableCatalogRepository
import com.tvflix.catalog.TorrentGamesCatalogRepository
import com.tvflix.engine.TorrServeEngineRepository
import com.tvflix.shared.catalog.CatalogRepository
import com.tvflix.shared.engine.EngineRepository
import com.tvflix.shared.mock.MockCatalogRepository
import com.tvflix.shared.mock.MockEngineRepository
import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.TorrentVariant
import com.tvflix.shared.player.Player
import com.tvflix.ui.settings.CatalogSourceSettings
import org.slf4j.LoggerFactory
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale

class DesktopDependencies(
    val catalogRepository: CatalogRepository,
    val engineRepository: EngineRepository,
    val player: Player,
    val usesMockRepositories: Boolean,
    val paths: DesktopPaths = DesktopPaths.current().apply { ensureDirectories() },
    val settingsStore: CatalogSourceSettingsStore = CatalogSourceSettingsStore(paths.configDir),
    val playbackHistoryStore: DesktopPlaybackHistoryStore = DesktopPlaybackHistoryStore(paths.configDir),
    private val switchableCatalog: SwitchableCatalogRepository? =
        catalogRepository as? SwitchableCatalogRepository
) : AutoCloseable {
    val cacheDir: File
        get() = paths.cacheDir

    @Volatile
    var sourceSettings: CatalogSourceSettings = settingsStore.load()
        private set

    init {
        applySourceSettings(sourceSettings)
    }

    /**
     * Persists the new settings and swaps the catalog repository in place,
     * so a source/cookies change takes effect without an app restart.
     * In mock mode the repository stays a mock and only persistence happens.
     */
    fun applySourceSettings(settings: CatalogSourceSettings) {
        sourceSettings = settings
        settingsStore.save(settings)
        switchableCatalog?.swap(
            CatalogRepositories.create(
                source = settings.source,
                rutrackerCookies = settings.rutrackerCookies(),
                rutrackerUserAgent = settings.userAgent
            )
        )
    }

    suspend fun checkRutrackerAccess(): Boolean = CatalogRepositories.checkRutrackerAccess(
        cookies = sourceSettings.rutrackerCookies(),
        userAgent = sourceSettings.userAgent
    )

    suspend fun variants(item: CatalogItem): List<TorrentVariant> =
        (switchableCatalog?.current as? TorrentGamesCatalogRepository)?.variants(item).orEmpty()

    suspend fun resolveMagnet(item: CatalogItem, variantId: String? = null): String? =
        when (val repository = switchableCatalog?.current) {
            is RutorCatalogRepository -> repository.resolveMagnet(item)
            is RutrackerCatalogRepository -> repository.resolveMagnet(item)
            is TorrentGamesCatalogRepository -> repository.resolveMagnet(item, variantId)
            else -> null
        }

    override fun close() {
        // PlaybackViewModel owns the coroutine used to stop the engine.
    }

    companion object {
        private val logger = LoggerFactory.getLogger(DesktopDependencies::class.java)

        fun create(): DesktopDependencies {
            val paths = DesktopPaths.current().apply { ensureDirectories() }
            val binaryPath = torrServerBinaryPath(paths)
            val binary = binaryPath?.let(::File)
            return if (isExecutableBinary(binary)) {
                val executable = checkNotNull(binary)
                val store = CatalogSourceSettingsStore(paths.configDir)
                val settings = store.load()
                logger.info("Using {} catalog and TorrServe engine: {}", settings.source, executable.absolutePath)
                DesktopDependencies(
                    catalogRepository = SwitchableCatalogRepository(
                        CatalogRepositories.create(
                            source = settings.source,
                            rutrackerCookies = settings.rutrackerCookies(),
                            rutrackerUserAgent = settings.userAgent
                        )
                    ),
                    engineRepository = TorrServeEngineRepository(
                        serverBinaryPath = executable.absolutePath,
                        serverWorkingDirectory = File(paths.cacheDir, "torrserver").apply { mkdirs() }
                    ),
                    player = ExternalProcessPlayer(),
                    usesMockRepositories = false,
                    paths = paths,
                    settingsStore = store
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
                    usesMockRepositories = true,
                    paths = paths
                )
            }
        }

        internal fun torrServerBinaryPath(paths: DesktopPaths): String? =
            System.getProperty("tvflix.torrserver.binary")?.takeIf { it.isNotBlank() }
                ?: System.getenv("TVFLIX_TORRSERVER_BINARY")?.takeIf { it.isNotBlank() }
                ?: runCatching { bundledTorrServerBinary(paths)?.absolutePath }
                    .onFailure { logger.warn("Cannot extract bundled TorrServer", it) }
                    .getOrNull()

        internal fun isExecutableBinary(
            binary: File?,
            osName: String = System.getProperty("os.name")
        ): Boolean = binary?.isFile == true &&
            (osName.lowercase(Locale.ROOT).contains("windows") || binary.canExecute())

        internal fun bundledTorrServerBinary(
            paths: DesktopPaths,
            osName: String = System.getProperty("os.name"),
            resourceLoader: () -> InputStream? = {
                DesktopDependencies::class.java.getResourceAsStream(
                    "/native/MatriX.145/TorrServer.exe"
                )
            }
        ): File? {
            if (!osName.lowercase(Locale.ROOT).contains("windows")) return null
            val target = File(paths.cacheDir, "native/MatriX.145/TorrServer.exe")
            if (target.isFile) return target
            val input = resourceLoader() ?: return null
            target.parentFile.mkdirs()
            val temporary = File(target.parentFile, "${target.name}.tmp")
            input.use { stream ->
                temporary.outputStream().use { output -> stream.copyTo(output) }
            }
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            return target
        }
    }
}
