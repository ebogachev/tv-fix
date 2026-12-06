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

class DesktopDependencies(
    val catalogRepository: CatalogRepository,
    val engineRepository: EngineRepository,
    val player: Player,
    val usesMockRepositories: Boolean,
    val cacheDir: File = File(System.getProperty("user.home"), ".cache/tv-flix").apply { mkdirs() },
    val settingsStore: CatalogSourceSettingsStore = CatalogSourceSettingsStore(cacheDir),
    val playbackHistoryStore: DesktopPlaybackHistoryStore = DesktopPlaybackHistoryStore(cacheDir),
    private val switchableCatalog: SwitchableCatalogRepository? =
        catalogRepository as? SwitchableCatalogRepository
) : AutoCloseable {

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
            val binaryPath = torrServerBinaryPath()
            val binary = binaryPath?.let(::File)
            return if (binary?.isFile == true && binary.canExecute()) {
                val cacheDir = File(System.getProperty("user.home"), ".cache/tv-flix").apply { mkdirs() }
                val store = CatalogSourceSettingsStore(cacheDir)
                val settings = store.load()
                logger.info("Using {} catalog and TorrServe engine: {}", settings.source, binary.absolutePath)
                DesktopDependencies(
                    catalogRepository = SwitchableCatalogRepository(
                        CatalogRepositories.create(
                            source = settings.source,
                            rutrackerCookies = settings.rutrackerCookies(),
                            rutrackerUserAgent = settings.userAgent
                        )
                    ),
                    engineRepository = TorrServeEngineRepository(serverBinaryPath = binary.absolutePath),
                    player = ExternalProcessPlayer(),
                    usesMockRepositories = false,
                    cacheDir = cacheDir,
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
                    usesMockRepositories = true
                )
            }
        }

        internal fun torrServerBinaryPath(): String? =
            System.getProperty("tvflix.torrserver.binary")?.takeIf { it.isNotBlank() }
                ?: System.getenv("TVFLIX_TORRSERVER_BINARY")?.takeIf { it.isNotBlank() }
    }
}
