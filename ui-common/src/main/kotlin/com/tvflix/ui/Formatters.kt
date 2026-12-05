package com.tvflix.ui

import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.Quality
import java.util.Locale

internal fun qualityLabel(quality: Quality): String = when (quality) {
    Quality.CAMRIP -> "CAMRip"
    Quality.SD -> "SD"
    Quality.HD_720 -> "720p HD"
    Quality.FHD_1080 -> "1080p Full HD"
    Quality.UHD_2160 -> "2160p UHD"
    Quality.REMUX -> "REMUX"
    Quality.UNKNOWN -> "Не указано"
}

internal fun itemQualityLabel(item: CatalogItem): String = item.qualityLabel ?: qualityLabel(item.quality)

internal fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes Б"
    val units = listOf("КБ", "МБ", "ГБ", "ТБ")
    var value = bytes.toDouble()
    var unitIndex = -1
    while (value >= 1024 && unitIndex < units.lastIndex) {
        value /= 1024
        unitIndex++
    }
    return String.format(Locale.US, "%.1f %s", value, units[unitIndex])
}

internal fun peersLabel(seeds: Int, leeches: Int): String =
    if (leeches > 0) "$seeds/$leeches" else seeds.toString()

internal fun cardMetaLine(item: CatalogItem): String {
    val meta = "${itemQualityLabel(item)} · ${formatBytes(item.sizeBytes)}"
    return if (item.seeds == 0 && item.leeches == 0) meta else "$meta · ${peersLabel(item.seeds, item.leeches)}"
}

internal fun formatDuration(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours <= 0 -> "$rest мин"
        rest == 0 -> "$hours ч"
        else -> "$hours ч $rest мин"
    }
}
