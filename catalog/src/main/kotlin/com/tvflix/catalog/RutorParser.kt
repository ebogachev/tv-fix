package com.tvflix.catalog

import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import org.jsoup.Jsoup
import kotlin.math.roundToLong

internal object RutorParser {
    private val yearRegex = Regex("(?<!\\d)((?:19|20)\\d{2})(?!\\d)")
    private val parenthesizedYearRegex = Regex("\\([^)]*?((?:19|20)\\d{2})[^)]*?\\)")
    private val shortDateYearRegex = Regex("(?i)\\d{1,2}[-\\s][\\p{L}]{3,12}[-\\s](\\d{2})(?!\\d)")
    private val sizeRegex = Regex("(?i)(\\d+(?:[.,]\\d+)?)\\s*(B|KB|MB|GB|TB|KIB|MIB|GIB|TIB)\\b")
    private val digitsRegex = Regex("\\d+")
    private val torrentIdRegex = Regex("/torrent/(\\d+)")
    private val infoHashRegex = Regex("[?&]xt=urn:btih:([^&]+)", RegexOption.IGNORE_CASE)
    private val technicalTitleRegex = Regex(
        "(?i)\\b(?:CAMRIP|TELECINE|TS|BDRIP|BLURAY|WEB[- ]?DL|WEBRIP|HDRIP|DVDRIP|HDTV|" +
            "720P|1080P|2160P|REMUX|4K|X264|X265|HEVC)\\b"
    )
    private val dotsBetweenWordsRegex = Regex("(?<=[\\p{L}\\d])\\.(?=[\\p{L}\\d])")
    private val whitespaceRegex = Regex("\\s+")
    private val seriesRegex = Regex(
        "(?i)(?:\\bS\\d{1,2}(?:E\\d{1,3})?\\b|\\bSEASON\\s+\\d+\\b|СЕЗОН\\s*\\d+|\\bСЕРИИ?\\b)"
    )

    fun parse(html: String, defaultType: ContentType, inferType: Boolean = false): List<CatalogItem> {
        val document = Jsoup.parse(html)
        return document.select("tr.gai, tr.tum").mapNotNull { row ->
            val cells = row.select("td")
            val titleLink = row.selectFirst("a[href^=\"/torrent/\"], a[href*=\"/torrent/\"]")
                ?: return@mapNotNull null
            val magnet = row.selectFirst("a[href^=\"magnet:\"]")?.attr("href")
                ?: return@mapNotNull null
            val sizeText = cells.asSequence()
                .map { it.text().replace('\u00a0', ' ') }
                .firstOrNull { sizeRegex.containsMatchIn(it) }
                ?: return@mapNotNull null
            val rawTitle = titleLink.text()
            val normalized = normalize(rawTitle, cells.firstOrNull()?.text().orEmpty())
            val seedText = row.selectFirst(".green")?.text()
                ?: cells.getOrNull(cells.size - 2)?.text().orEmpty()
            val type = when {
                inferType && !seriesRegex.containsMatchIn(rawTitle) -> ContentType.MOVIE
                defaultType == ContentType.SERIES || seriesRegex.containsMatchIn(rawTitle) -> ContentType.SERIES
                else -> ContentType.MOVIE
            }
            CatalogItem(
                id = itemId(titleLink.attr("href"), magnet, rawTitle),
                type = type,
                title = normalized.title,
                year = normalized.year,
                quality = normalized.quality,
                sizeBytes = parseSize(sizeText) ?: return@mapNotNull null,
                seeds = digitsRegex.find(seedText)?.value?.toIntOrNull() ?: 0,
                magnet = magnet
            )
        }
    }

    fun normalize(rawTitle: String, date: String = ""): NormalizedTitle {
        val decoded = Jsoup.parseBodyFragment(rawTitle).text()
            .replace('\u00a0', ' ')
            .replace(dotsBetweenWordsRegex, " ")
        val yearMatch = parenthesizedYearRegex.find(decoded) ?: yearRegex.find(decoded)
        val titleEnd = yearMatch?.range?.first ?: listOfNotNull(
            decoded.indexOf('[').takeIf { it >= 0 },
            decoded.indexOf('|').takeIf { it >= 0 },
            technicalTitleRegex.find(decoded)?.range?.first
        ).minOrNull() ?: decoded.length
        val title = decoded.substring(0, titleEnd)
            .replace(Regex("\\[[^]]*]"), " ")
            .replace(whitespaceRegex, " ")
            .trim()
            .trimEnd('-', '–', '—', '/', '|', ',', ':', '(', '[', ' ')
            .ifBlank { decoded.trim() }
        val year = yearMatch?.let { match ->
            yearRegex.find(match.value)?.groupValues?.get(1)?.toIntOrNull()
                ?: match.groupValues.getOrNull(1)?.toIntOrNull()
        } ?: yearFromDate(date)
        return NormalizedTitle(title, year, detectQuality(decoded))
    }

    fun parseSize(value: String): Long? {
        val match = sizeRegex.find(value.replace('\u00a0', ' ')) ?: return null
        val amount = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        val multiplier = when (match.groupValues[2].uppercase()) {
            "B" -> 1L
            "KB", "KIB" -> 1024L
            "MB", "MIB" -> 1024L * 1024
            "GB", "GIB" -> 1024L * 1024 * 1024
            "TB", "TIB" -> 1024L * 1024 * 1024 * 1024
            else -> return null
        }
        return (amount * multiplier).roundToLong()
    }

    private fun detectQuality(title: String): Quality = when {
        Regex("(?i)\\bREMUX\\b").containsMatchIn(title) -> Quality.REMUX
        Regex("(?i)\\b(?:2160P|4K|UHD)\\b").containsMatchIn(title) -> Quality.UHD_2160
        Regex("(?i)\\b1080[PI]\\b").containsMatchIn(title) -> Quality.FHD_1080
        Regex("(?i)\\b720[PI]\\b").containsMatchIn(title) -> Quality.HD_720
        Regex("(?i)\\b(?:CAMRIP|CAM|TS|TELECINE)\\b").containsMatchIn(title) -> Quality.CAMRIP
        Regex("(?i)\\b(?:480P|SD|DVDRIP|HDTV)\\b").containsMatchIn(title) -> Quality.SD
        else -> Quality.UNKNOWN
    }

    private fun yearFromDate(date: String): Int? {
        yearRegex.find(date)?.let { return it.groupValues[1].toInt() }
        val shortYear = shortDateYearRegex.find(date)?.groupValues?.get(1)?.toIntOrNull()
            ?: return null
        return if (shortYear <= 68) 2000 + shortYear else 1900 + shortYear
    }

    private fun itemId(torrentUrl: String, magnet: String, rawTitle: String): String {
        torrentIdRegex.find(torrentUrl)?.let { return "rutor-${it.groupValues[1]}" }
        infoHashRegex.find(magnet)?.let { return "rutor-${it.groupValues[1].lowercase()}" }
        return "rutor-${(rawTitle + magnet).hashCode().toUInt().toString(16)}"
    }
}

internal data class NormalizedTitle(
    val title: String,
    val year: Int?,
    val quality: Quality
)
