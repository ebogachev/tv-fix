package com.tvflix.catalog

import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
import com.tvflix.shared.model.Quality
import com.tvflix.shared.model.TorrentVariant
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

internal object TorrentGamesParser {
    private const val BASE_URL = "https://torrent-games.games"
    private val detailsIdRegex = Regex("/load/(?:[^/]+/)?(\\d+)-[^/]+\\.html(?:$|[?#])")
    private val downloadIdRegex = Regex("[?&]id=(\\d+)(?:&|$)")
    private val yearRegex = Regex("(?<!\\d)((?:19|20)\\d{2})(?!\\d)")
    private val technicalTitleRegex = Regex(
        "(?i)\\b(?:CAMRIP|TELECINE|TS|BDRIP|BLURAY|WEB[- ]?DLRIP|WEB[- ]?DL|WEBRIP|HDRIP|" +
            "DVDRIP|HDTV|720P|1080P|2160P|REMUX|4K|X264|X265|HEVC)\\b"
    )
    private val seasonBracketRegex = Regex("(?i)\\[S\\d{1,2}(?:-\\d{1,2})?]")
    private val whitespaceRegex = Regex("\\s+")

    fun parseReleases(
        html: String,
        defaultType: ContentType,
        seriesCategory: Boolean = false
    ): List<ParsedRelease> {
        val document = Jsoup.parse(html, BASE_URL)
        return document.select(
            "#dle-content .poster__favajax.legacy-card > a.poster-item[href], " +
                "#dle-content li.lt-card > a.poster-item[href]"
        ).mapNotNull { link ->
            val detailsUrl = link.absUrl("href").ifBlank { link.attr("href") }
            val id = detailsIdRegex.find(detailsUrl)?.groupValues?.get(1)
                ?: return@mapNotNull null
            val rawTitle = link.selectFirst(".poster-item__title, .lt-game-title")?.text()
                ?.takeIf { it.isNotBlank() }
                ?: link.attr("title")
            val normalized = normalize(rawTitle)
            val type = if (seriesCategory || TitleParsing.seriesRegex.containsMatchIn(rawTitle)) {
                ContentType.SERIES
            } else {
                defaultType
            }
            val sizeText = link.selectFirst(".item__label[title*=Размер], .lt-size")?.text().orEmpty()
            val posterUrl = link.selectFirst("img")?.let { image ->
                image.absUrl("src").ifBlank { image.absUrl("data-src") }
            }?.takeIf { it.isNotBlank() }
            ParsedRelease(
                detailsUrl = detailsUrl,
                item = CatalogItem(
                    id = "torrentgames-$id",
                    type = type,
                    title = normalized.title,
                    year = normalized.year,
                    quality = normalized.quality,
                    sizeBytes = TitleParsing.parseSize(sizeText) ?: 0,
                    seeds = 0,
                    magnet = "",
                    posterUrl = posterUrl
                )
            )
        }.distinctBy { it.detailsUrl }
    }

    fun hasNextPage(html: String): Boolean {
        val document = Jsoup.parse(html, BASE_URL)
        return document.selectFirst("link[rel=next][href*=/page/]") != null ||
            document.selectFirst(".pagination__btn-loader a[href*=/page/]") != null
    }

    fun parseDetails(html: String): ParsedTorrentGamesDetails {
        val document = Jsoup.parse(html, BASE_URL)
        val body = document.selectFirst(".page__text.full-text")
        val sizeText = document.select(".page__list li").firstOrNull { row ->
            row.selectFirst("span")?.text()?.trim()?.equals("Размер:", ignoreCase = true) == true
        }?.text()
        val variants = document.select(".page__text.full-text article.film-version-card").mapNotNull { card ->
            val link = card.selectFirst("a[href*=do=download][href*=id=]") ?: return@mapNotNull null
            val id = downloadIdRegex.find(link.attr("href"))?.groupValues?.get(1) ?: return@mapNotNull null
            val label = card.selectFirst("h3")?.text()?.trim()
                ?: card.selectFirst("p")?.text()?.trim()
                ?: "Вариант $id"
            TorrentVariant(id, label)
        }.distinctBy { it.id }
        val downloadUrl = document.selectFirst(
            "#page__dl a[href*=do=download][href*=id=], a[href*=do=download][href*=id=]"
        )?.absUrl("href")
        return ParsedTorrentGamesDetails(
            posterUrl = document.selectFirst(".page__poster img")?.absUrl("src")
                ?.takeIf { it.isNotBlank() },
            description = body?.let { extractDescription(it) },
            sizeBytes = sizeText?.let { TitleParsing.parseSize(it) },
            downloadId = variants.firstOrNull()?.id
                ?: downloadUrl?.let { downloadIdRegex.find(it)?.groupValues?.get(1) },
            variants = variants,
            genres = body?.let { extractField(it, "Жанр") }?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                .orEmpty(),
            country = body?.let { extractField(it, "Страна") },
            durationMinutes = body?.let { extractField(it, "Продолжительность") }
                ?.let(RutrackerParser::parseDuration),
            dubbing = body?.let {
                extractField(it, "Озвучивание") ?: extractField(it, "Перевод")
            },
            director = body?.let {
                extractField(it, "Режиссер") ?: extractField(it, "Режиссёр")
            },
            cast = body?.let { extractField(it, "В ролях") }
        )
    }

    fun normalize(rawTitle: String): NormalizedTitle {
        val decoded = Jsoup.parseBodyFragment(rawTitle).text()
            .replace('\u00a0', ' ')
            .replace(whitespaceRegex, " ")
            .trim()
        val yearMatch = yearRegex.find(decoded)
        val titleEnd = listOfNotNull(
            yearMatch?.range?.first,
            technicalTitleRegex.find(decoded)?.range?.first,
            seasonBracketRegex.find(decoded)?.range?.first
        ).minOrNull() ?: decoded.length
        val title = decoded.substring(0, titleEnd)
            .trim()
            .trimEnd('-', '–', '—', '/', '|', ',', ':', '(', '[', ' ')
            .ifBlank { decoded }
        return NormalizedTitle(
            title = title,
            year = yearMatch?.groupValues?.get(1)?.toIntOrNull(),
            quality = TitleParsing.detectQuality(decoded)
        )
    }

    private fun extractDescription(body: Element): String? =
        extractField(body, "Сюжет") ?: (body.children().firstOrNull { it.hasClass("media-synopsis") }?.selectFirst("p")
            ?: body.children().firstOrNull { it.tagName() == "p" })?.text()
            ?.replace(whitespaceRegex, " ")?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: extractField(body, "Сюжет")

    private fun extractField(body: Element, label: String): String? {
        val fieldRegex = Regex("(?iu)^\\s*$label\\s*:\\s*(.+)$")
        return body.select("p").asSequence()
            .map { it.text().replace('\u00a0', ' ').replace(whitespaceRegex, " ").trim() }
            .mapNotNull { fieldRegex.find(it)?.groupValues?.get(1)?.trim() }
            .firstOrNull { it.isNotEmpty() }
    }
}

internal data class ParsedTorrentGamesDetails(
    val posterUrl: String?,
    val description: String?,
    val sizeBytes: Long?,
    val downloadId: String?,
    val variants: List<TorrentVariant> = emptyList(),
    val genres: List<String>,
    val country: String?,
    val durationMinutes: Int?,
    val dubbing: String?,
    val director: String?,
    val cast: String?
)
