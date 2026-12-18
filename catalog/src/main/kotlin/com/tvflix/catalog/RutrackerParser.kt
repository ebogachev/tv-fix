package com.tvflix.catalog

import com.tvflix.shared.model.CatalogItem
import com.tvflix.shared.model.ContentType
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

internal object RutrackerParser {
    private const val BASE_URL = "https://rutracker.org/forum/"
    private val topicIdRegex = Regex("[?&]t=(\\d+)")
    private val startRegex = Regex("[?&]start=(\\d+)")
    private val yearBracketRegex = Regex(
        "\\[\\s*((?:19|20)\\d{2})(?:\\s*[-–—/]\\s*(?:(?:19|20)\\d{2})?)?\\s*,([^]]*)]"
    )
    private val whitespaceRegex = Regex("\\s+")
    private val seasonSegmentRegex = Regex("(?iu)^(?:сезон|серии?|seasons?|episodes?)\\b")
    private val rutrackerSeriesRegex = Regex(
        "(?iu)(?:сезон\\s*[:№]?\\s*\\d+|серии?\\s*[:№]?\\s*\\d+)"
    )
    private val qualityLabelRegex = Regex(
        "(?i)(?:rip|web[- ]?dl|webrip|dvd|blu[- ]?ray|remux|hdtv|cam|telesync|" +
            "\\d{3,4}[pi]|uhd|avc|hevc|x26[45])"
    )
    private val clockDurationRegex = Regex("(\\d{1,3}):(\\d{2})(?::(\\d{2}))?")
    private val minutesDurationRegex = Regex("(?iu)(\\d{1,4})\\s*(?:мин\\.|мин\\b)")

    private val fieldLabels = mapOf(
        "Страна" to "country",
        "Жанр" to "genres",
        "Год выпуска" to "year",
        "Продолжительность" to "duration",
        "Озвучивание" to "dubbing",
        "Перевод" to "dubbing",
        "Режиссер" to "director",
        "Режиссёр" to "director",
        "В ролях" to "cast",
        "Описание" to "description",
        "Тип релиза" to "releaseType"
    )

    private val knownCountries = setOf(
        "США", "Россия", "СССР", "СНГ", "Украина", "Беларусь", "Казахстан", "Грузия", "Армения",
        "Азербайджан", "Эстония", "Латвия", "Литва", "Молдова", "Узбекистан", "Киргизия",
        "Таджикистан", "Туркменистан", "Великобритания", "Франция", "Германия", "Италия",
        "Испания", "Португалия", "Нидерланды", "Голландия", "Бельгия", "Люксембург", "Австрия",
        "Швейцария", "Ирландия", "Польша", "Чехия", "Чехословакия", "Словакия", "Венгрия",
        "Болгария", "Румыния", "Сербия", "Хорватия", "Словения", "Греция", "Кипр", "Мальта",
        "Албания", "Швеция", "Норвегия", "Дания", "Финляндия", "Исландия", "Канада", "Мексика",
        "Бразилия", "Аргентина", "Чили", "Колумбия", "Перу", "Уругвай", "Куба", "Австралия",
        "Новая Зеландия", "Япония", "Китай", "Гонконг", "Тайвань", "Корея", "Южная Корея",
        "КНДР", "Индия", "Турция", "Таиланд", "Вьетнам", "Индонезия", "Малайзия", "Сингапур",
        "Филиппины", "Монголия", "Пакистан", "Иран", "Израиль", "ОАЭ", "Саудовская Аравия",
        "Египет", "ЮАР", "Марокко", "Тунис", "Алжир", "Нигерия", "Кения"
    )

    fun parseForumTopics(html: String, defaultType: ContentType): List<ParsedTopic> {
        val document = Jsoup.parse(html, BASE_URL)
        return document.select("tr.hl-tr").mapNotNull { row ->
            val link = row.selectFirst("a.tt-text[href*=viewtopic.php]") ?: return@mapNotNull null
            val topicId = topicIdRegex.find(link.attr("href"))?.groupValues?.get(1)
                ?: return@mapNotNull null
            val rawTitle = link.text()
            val title = parseTitle(rawTitle)
            ParsedTopic(
                detailsUrl = "viewtopic.php?t=$topicId",
                item = CatalogItem(
                    id = "rutracker-$topicId",
                    type = detectType(rawTitle, defaultType),
                    title = title.title,
                    year = title.year,
                    quality = TitleParsing.detectQuality(rawTitle),
                    sizeBytes = row.selectFirst("a.dl-stub")?.text()
                        ?.let { TitleParsing.parseSize(it) } ?: 0,
                    seeds = row.selectFirst("span.seedmed b")?.text()?.toIntOrNull() ?: 0,
                    magnet = "",
                    originalTitle = title.originalTitle,
                    country = title.country,
                    genres = title.genres,
                    director = title.director,
                    qualityLabel = title.qualityLabel,
                    leeches = row.selectFirst("span.leechmed b")?.text()?.toIntOrNull() ?: 0
                )
            )
        }
    }

    fun hasNextPage(html: String, currentStart: Int): Boolean {
        val document = Jsoup.parse(html, BASE_URL)
        return document.select("a.pg[href]").any { link ->
            val start = startRegex.find(link.attr("href"))?.groupValues?.get(1)?.toIntOrNull()
            start != null && start > currentStart
        }
    }

    fun parseTopicDetails(html: String): ParsedTopicDetails {
        val document = Jsoup.parse(html, BASE_URL)
        val rawTitle = document.selectFirst("h1.maintitle a, h1.maintitle")?.text().orEmpty()
        val body = document.selectFirst(".post_body")
        val fields = body?.let { extractFields(it) }.orEmpty()
        val title = parseTitle(rawTitle)
        val qualityLabel = fields["releaseType"] ?: title.qualityLabel
        return ParsedTopicDetails(
            title = title,
            magnet = document.selectFirst("a.magnet-link[href^=magnet:]")?.attr("href"),
            posterUrl = body?.let { posterFrom(it) },
            description = fields["description"],
            country = fields["country"] ?: title.country,
            genres = fields["genres"]?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }
                ?: title.genres,
            year = fields["year"]?.toIntOrNull() ?: title.year,
            durationMinutes = fields["duration"]?.let { parseDuration(it) },
            dubbing = fields["dubbing"],
            director = fields["director"] ?: title.director,
            cast = fields["cast"],
            qualityLabel = qualityLabel,
            quality = qualityLabel?.let { TitleParsing.detectQuality(it) }
                ?: TitleParsing.detectQuality(rawTitle)
        )
    }

    fun parseTitle(rawTitle: String): RutrackerTitle {
        val decoded = Jsoup.parseBodyFragment(rawTitle).text()
            .replace('\u00a0', ' ')
            .replace(whitespaceRegex, " ")
            .trim()
        val bracket = yearBracketRegex.find(decoded)
        var head = if (bracket != null) decoded.substring(0, bracket.range.first) else decoded
        var year: Int? = null
        var country: String? = null
        var genres: List<String> = emptyList()
        var qualityLabel: String? = null
        if (bracket != null) {
            year = bracket.groupValues[1].toIntOrNull()
            val parts = bracket.groupValues[2].split(',')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableList()
            if (parts.lastOrNull()?.let { qualityLabelRegex.containsMatchIn(it) } == true) {
                qualityLabel = parts.removeAt(parts.size - 1)
            }
            val countries = parts.takeWhile { it in knownCountries }
            if (countries.isNotEmpty()) {
                country = countries.joinToString(", ")
            }
            genres = parts.drop(countries.size)
        }
        var director: String? = null
        head = head.trim()
        if (head.endsWith(')')) {
            val open = head.lastIndexOf('(')
            if (open >= 0) {
                director = head.substring(open + 1, head.length - 1).trim().ifBlank { null }
                head = head.substring(0, open).trim()
            }
        }
        val segments = head.split(" / ")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { seasonSegmentRegex.containsMatchIn(it) }
        val title = segments.firstOrNull().orEmpty().ifBlank { decoded }
        val originalTitle = segments.drop(1).joinToString(" / ").ifBlank { null }
        return RutrackerTitle(title, originalTitle, year, country, genres, qualityLabel, director)
    }

    fun detectType(rawTitle: String, defaultType: ContentType): ContentType =
        if (TitleParsing.seriesRegex.containsMatchIn(rawTitle) ||
            rutrackerSeriesRegex.containsMatchIn(rawTitle)
        ) {
            ContentType.SERIES
        } else {
            defaultType
        }

    internal fun parseDuration(value: String): Int? {
        clockDurationRegex.find(value)?.let { match ->
            val hours = match.groupValues[1].toInt()
            val minutes = match.groupValues[2].toInt()
            val seconds = match.groupValues[3].toIntOrNull() ?: 0
            return Math.round((hours * 3600 + minutes * 60 + seconds) / 60.0).toInt()
        }
        minutesDurationRegex.find(value)?.let { return it.groupValues[1].toInt() }
        return null
    }

    private fun posterFrom(body: Element): String? {
        val candidates = body.select("var.postImg[title]").filter { image ->
            image.parents().none { it.hasClass("sp-body") }
        }
        return candidates.firstOrNull { it.hasClass("postImgAligned") }?.attr("title")
            ?: candidates.firstOrNull()?.attr("title")
    }

    private fun extractFields(body: Element): Map<String, String> {
        val fields = linkedMapOf<String, String>()
        for (label in body.select("span.post-b")) {
            val key = fieldLabels[label.text().trim().trimEnd(':')] ?: continue
            if (key in fields) continue
            val value = followingText(label)
            if (value.isNotEmpty()) fields[key] = value
        }
        return fields
    }

    private fun followingText(label: Element): String {
        val value = StringBuilder()
        var node: Node? = label.nextSibling()
        while (node != null && !isFieldBoundary(node)) {
            when (node) {
                is TextNode -> value.append(node.text())
                is Element -> value.append(node.text())
            }
            node = node.nextSibling()
        }
        return value.toString()
            .removePrefix(":")
            .replace(whitespaceRegex, " ")
            .trim()
    }

    private fun isFieldBoundary(node: Node): Boolean {
        if (node !is Element) return false
        return node.tagName() == "hr" ||
            node.tagName() == "div" ||
            node.hasClass("post-b")
    }
}

internal data class ParsedTopic(
    val detailsUrl: String,
    val item: CatalogItem
)

internal data class RutrackerTitle(
    val title: String,
    val originalTitle: String?,
    val year: Int?,
    val country: String?,
    val genres: List<String>,
    val qualityLabel: String?,
    val director: String?
)

internal data class ParsedTopicDetails(
    val title: RutrackerTitle,
    val magnet: String?,
    val posterUrl: String?,
    val description: String?,
    val country: String?,
    val genres: List<String>,
    val year: Int?,
    val durationMinutes: Int?,
    val dubbing: String?,
    val director: String?,
    val cast: String?,
    val qualityLabel: String?,
    val quality: com.tvflix.shared.model.Quality
)
