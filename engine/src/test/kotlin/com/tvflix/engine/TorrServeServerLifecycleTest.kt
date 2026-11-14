package com.tvflix.engine

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class TorrServeServerLifecycleTest {
    @Test
    fun delegatesStartupAndShutdownToPlatformLifecycle() = runBlocking {
        val api = LifecycleApi()
        val lifecycle = RecordingLifecycle()
        val repository = TorrServeEngineRepository(
            api = api,
            baseUrl = TorrServeEngineRepository.DEFAULT_BASE_URL,
            serverBinaryPath = null,
            pollIntervalMillis = 1,
            serverStartTimeoutMillis = 100,
            serverLifecycle = lifecycle
        )

        repository.startServer()
        repository.stopServer()

        assertEquals(1, lifecycle.startCalls)
        assertEquals(1, lifecycle.stopCalls)
        assertEquals(1, api.shutdownCalls)
        assertEquals(2, api.echoCalls)
    }

    @Test
    fun doesNotRestartRunningServer() = runBlocking {
        val api = LifecycleApi(alreadyRunning = true)
        val lifecycle = RecordingLifecycle()
        val repository = TorrServeEngineRepository(
            api = api,
            baseUrl = TorrServeEngineRepository.DEFAULT_BASE_URL,
            serverBinaryPath = null,
            serverLifecycle = lifecycle
        )

        repository.startServer()

        assertEquals(0, lifecycle.startCalls)
        assertEquals(1, api.echoCalls)
    }

    private class RecordingLifecycle : EngineServerLifecycle {
        var startCalls = 0
        var stopCalls = 0

        override fun start() {
            startCalls++
        }

        override fun stop() {
            stopCalls++
        }
    }

    private class LifecycleApi(private val alreadyRunning: Boolean = false) : TorrServeApi {
        var echoCalls = 0
        var shutdownCalls = 0

        override fun echo(): String {
            echoCalls++
            return if (alreadyRunning || echoCalls > 1) "MatriX.145" else ""
        }

        override fun shutdown() {
            shutdownCalls++
        }

        override fun add(magnet: String): TorrentStatus = error("Not used")
        override fun get(hash: String): TorrentStatus = error("Not used")
        override fun remove(hash: String) = Unit
        override fun getSettings(): MutableMap<String, Any?> = mutableMapOf()
        override fun setSettings(settings: Map<String, Any?>) = Unit
    }
}
