package com.tvflix.catalog

import com.tvflix.shared.model.Quality
import kotlin.math.roundToLong

internal object TitleParsing {
    private val exactSizeRegex = Regex("(?i)\\((\\d+)\\s+Bytes\\)")
    val sizeRegex = Regex(
        "(?iu)(\\d+(?:[.,]\\d+)?)\\s*(B|KB|MB|GB|TB|KIB|MIB|GIB|TIB|КБ|МБ|ГБ|ТБ)(?![\\p{L}\\d])"
    )
    val seriesRegex = Regex(
        "(?iu)(?:\\bS\\d{1,2}(?:E\\d{1,3})?\\b|\\bSEASON\\s+\\d+\\b|СЕЗОН(?:А|Ы|ОВ)?\\s*\\d+|" +
            "\\bСЕРИИ?\\b|\\[\\d{1,2}[xх]\\d{1,3}(?:[-–—]\\d{1,3})?(?:\\s+из\\s+\\d+)?])"
    )

    fun parseSize(value: String): Long? {
        val normalized = value.replace('\u00a0', ' ')
        exactSizeRegex.find(normalized)?.let { return it.groupValues[1].toLongOrNull() }
        val match = sizeRegex.find(normalized) ?: return null
        val amount = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val multiplier = when (match.groupValues[2].uppercase()) {
            "B" -> 1L
            "KB", "KIB", "КБ" -> 1024L
            "MB", "MIB", "МБ" -> 1024L * 1024
            "GB", "GIB", "ГБ" -> 1024L * 1024 * 1024
            "TB", "TIB", "ТБ" -> 1024L * 1024 * 1024 * 1024
            else -> return null
        }
        return (amount * multiplier).roundToLong()
    }

    fun detectQuality(title: String): Quality = when {
        Regex("(?i)\\b(?:BDREMUX|REMUX)\\b").containsMatchIn(title) -> Quality.REMUX
        Regex("(?i)\\b(?:2160P|4K|UHD)\\b").containsMatchIn(title) -> Quality.UHD_2160
        Regex("(?i)\\b1080[PI]\\b").containsMatchIn(title) -> Quality.FHD_1080
        Regex("(?i)\\b720[PI]\\b").containsMatchIn(title) -> Quality.HD_720
        Regex("(?i)\\b(?:CAMRIP|CAM|TS|TELECINE)\\b").containsMatchIn(title) -> Quality.CAMRIP
        Regex("(?i)\\b(?:480P|SD|DVDRIP|HDTV)\\b").containsMatchIn(title) -> Quality.SD
        else -> Quality.UNKNOWN
    }
}
