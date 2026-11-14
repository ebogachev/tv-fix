package com.tvflix.shared.cache

import com.tvflix.shared.model.CacheSettings

object CachePolicy {

    const val MIN_BYTES = 16L * 1024 * 1024
    const val MAX_BYTES = 512L * 1024 * 1024

    private val GB = 1024L * 1024 * 1024
    private val MB = 1024L * 1024

    private val tiers = listOf(
        (700L * 1024 * 1024) to (32L * 1024 * 1024),
        (1500L * 1024 * 1024) to (48L * 1024 * 1024),
        (3L * 1024 * 1024 * 1024) to (64L * 1024 * 1024),
        (6L * 1024 * 1024 * 1024) to (96L * 1024 * 1024),
        (12L * 1024 * 1024 * 1024) to (128L * 1024 * 1024),
        (30L * 1024 * 1024 * 1024) to (192L * 1024 * 1024),
        (Long.MAX_VALUE) to (256L * 1024 * 1024)
    )

    /** Авто-размер кэша по таблице ступеней от размера файла. */
    fun autoCacheSize(fileSizeBytes: Long): Long {
        require(fileSizeBytes >= 0) { "fileSizeBytes must be >= 0" }
        return tiers.first { fileSizeBytes < it.first }.second
    }

    /**
     * Итоговый размер с учётом настроек и свободного места.
     * Требуется freeBytes >= 2 * cache, иначе ступень ниже (не ниже MIN).
     */
    fun resolve(settings: CacheSettings, fileSizeBytes: Long, freeBytes: Long): Long {
        var size = if (settings.auto) autoCacheSize(fileSizeBytes)
        else (settings.manualMb.toLong() * MB).coerceIn(MIN_BYTES, MAX_BYTES)
        while (size > MIN_BYTES && freeBytes < size * 2) {
            size /= 2
        }
        return size
    }
}
