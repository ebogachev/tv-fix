package com.tvflix.catalog

import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import org.jsoup.Jsoup
import kotlin.math.roundToLong

internal object RutorParser {
    private const val BASE_URL = "https://rutor.org.in"
    private val yearRegex = Regex("(?<!\\d)((?:19|20)\\d{2})(?!\\d)")
    private val parenthesizedYearRegex = Regex("\\([^)]*?((?:19|20)\\d{2})[^)]*?\\)")
    private val shortDateYearRegex = Regex("(?i)\\d{1,2}[-\\s][\\p{L}]{3,12}[-\\s](\\d{2})(?!\\d)")
    private val exactSizeRegex = Regex("(?i)\\((\\d+)\\s+Bytes\\)")
    private val sizeRegex = Regex(
        "(?iu)(\\d+(?:[.,]\\d+)?)\\s*(B|KB|MB|GB|TB|KIB|MIB|GIB|TIB|КБ|МБ|ГБ|ТБ)(?![\\p{L}\\d])"
    )
    private val digitsRegex = Regex("\\d+")
    private val torrentIdRegex = Regex("/torrent/(\\d+)")
    private val sourceIdRegex = Regex("-rutor-(\\d+)\\.html(?:$|[?#])")
    private val infoHashRegex = Regex("[?&]xt=urn:btih:([^&]+)", RegexOption.IGNORE_CASE)
    private val technicalTitleRegex = Regex(
        "(?i)\\b(?:CAMRIP|TELECINE|TS|BDRIP|BLURAY|WEB[- ]?DL|WEBRIP|HDRIP|DVDRIP|HDTV|" +
            "720P|1080P|2160P|REMUX|4K|X264|X265|HEVC)\\b"
    )
    private val dotsBetweenWordsRegex = Regex("(?<=[\\p{L}\\d])\\.(?=[\\p{L}\\d])")
    private val whitespaceRegex = Regex("\\s+")
    private val seriesRegex = Regex(
        "(?i)(?:\\bS\\d{1,2}(?:E\\d{1,3})?\\b|\\bSEASON\\s+\\d+\\b|СЕЗОН\\s*\\d+|" +
            "\\bСЕРИИ?\\b|\\[\\d{1,2}[xх]\\d{1,3}(?:[-–—]\\d{1,3})?(?:\\s+из\\s+\\d+)?])"
    )
    private val peerStatsRegex = Regex(
        "\"(\\d+)\"\\s*:\\s*\\{[^{}]*?\"seeders\"\\s*:\\s*(\\d+)"
    )

    fun parseReleases(
        html: String,
        defaultType: ContentType,
        inferType: Boolean = false
    ): List<ParsedRelease> {
        val document = Jsoup.parse(html, BASE_URL)
        return document.select("tr.release-row, tr.gai, tr.tum, article.search-result").mapNotNull { row ->
            val cells = row.select("td")
            val titleLink = row.selectFirst(".search-result-content h2 a[href]")
                ?: row.selectFirst(".dtitle a[href]")
                ?: row.selectFirst("a[href^=\"/torrent/\"], a[href*=\"/torrent/\"]")
                ?: return@mapNotNull null
            val detailsUrl = titleLink.absUrl("href").ifBlank { titleLink.attr("href") }
            val magnet = row.selectFirst("a[href^=\"magnet:\"]")?.attr("href").orEmpty()
            val sizeText = row.selectFirst(".release-size")?.text() ?: cells.asSequence()
                .map { it.text().replace('\u00a0', ' ') }
                .firstOrNull { sizeRegex.containsMatchIn(it) }
                ?: return@mapNotNull null
            val rawTitle = titleLink.text()
            val date = row.selectFirst(".release-day")?.text()
                ?: row.selectFirst(".search-result-meta span")?.text()
                ?: cells.firstOrNull()?.text().orEmpty()
            val normalized = normalize(rawTitle, date)
            val seedText = row.selectFirst(".lead")?.text()
                ?: row.selectFirst(".green")?.text()
                ?: cells.getOrNull(cells.size - 2)?.text().orEmpty()
            val kind = row.selectFirst(".release-kind")?.text()?.trim().orEmpty()
            val type = when {
                kind.equals("Сериал", ignoreCase = true) -> ContentType.SERIES
                kind.isNotEmpty() -> ContentType.MOVIE
                seriesRegex.containsMatchIn(rawTitle) -> ContentType.SERIES
                inferType -> ContentType.MOVIE
                else -> defaultType
            }
            val posterUrl = row.selectFirst(".release-poster img.dftd5, .search-result-poster img")
                ?.absUrl("src")
                ?.takeIf { it.isNotBlank() }
            ParsedRelease(
                detailsUrl = detailsUrl,
                item = CatalogItem(
                    id = itemId(detailsUrl, magnet, rawTitle),
                    type = type,
                    title = normalized.title,
                    year = normalized.year,
                    quality = normalized.quality,
                    sizeBytes = parseSize(sizeText) ?: 0,
                    seeds = digitsRegex.find(seedText)?.value?.toIntOrNull() ?: 0,
                    magnet = magnet,
                    posterUrl = posterUrl
                )
            )
        }
    }

    fun hasNextPage(html: String): Boolean {
        val document = Jsoup.parse(html, BASE_URL)
        val pagination = document.selectFirst(".pagination-next")
        if (pagination != null) return pagination.selectFirst("a[href]") != null
        return document.select("tr.release-row, tr.gai, tr.tum").size >= 24
    }

    fun parsePeerStats(json: String): Map<String, Int> = peerStatsRegex.findAll(json)
        .associate { it.groupValues[1] to it.groupValues[2].toInt() }

    fun magnetFromDetails(html: String): String? =
        Jsoup.parse(html).selectFirst("a[href^=\"magnet:\"]")?.attr("href")

    fun torrentUrlFromDetails(html: String): String? =
        Jsoup.parse(html).selectFirst("a.rutor-torrent-button[href*=\"do=download\"]")?.attr("href")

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

    private fun detectQuality(title: String): Quality = when {
        Regex("(?i)\\b(?:BDREMUX|REMUX)\\b").containsMatchIn(title) -> Quality.REMUX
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

    private fun itemId(detailsUrl: String, magnet: String, rawTitle: String): String {
        torrentIdRegex.find(detailsUrl)?.let { return "rutor-${it.groupValues[1]}" }
        sourceIdRegex.find(detailsUrl)?.let { return "rutor-${it.groupValues[1]}" }
        infoHashRegex.find(magnet)?.let { return "rutor-${it.groupValues[1].lowercase()}" }
        return "rutor-${(rawTitle + detailsUrl).hashCode().toUInt().toString(16)}"
    }
}

internal data class ParsedRelease(
    val detailsUrl: String,
    val item: CatalogItem
)

internal data class NormalizedTitle(
    val title: String,
    val year: Int?,
    val quality: Quality
)
