package com.rout.ext.id.komikcast

import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.serialization.json.JsonElement
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import org.jsoup.nodes.Document
import rout.annotation.Source
import rout.network.Fetch
import rout.network.get
import rout.network.rateLimit
import rout.source.RoutSource
import rout.source.SMangaUpdate
import rout.utils.asJsoup
import rout.utils.parseAs
import rout.utils.toJsonElement
import rout.utils.tryParse
import kotlin.time.Instant

@Source
abstract class Komikcast : RoutSource() {

    override fun OkHttpClient.Builder.configureClient(): OkHttpClient.Builder = rateLimit(3)

    private val catalogUrl: HttpUrl.Builder
        get() = "$baseUrl/index.php".toHttpUrl().newBuilder().addQueryParameter("page", "catalog")

    // ============================== Popular ===============================
    override suspend fun getPopularManga(page: Int): MangasPage = fetchCatalog(
        catalogUrl
            .addQueryParameter("sort", "popular")
            .addQueryParameter("p", page.toString())
            .build(),
    )

    // =============================== Latest ===============================
    override suspend fun getLatestUpdates(page: Int): MangasPage = fetchCatalog(
        catalogUrl
            .addQueryParameter("sort", "updated")
            .addQueryParameter("p", page.toString())
            .build(),
    )

    // =============================== Search ===============================
    override suspend fun getSearchMangaList(page: Int, query: String, filters: FilterList): MangasPage {
        val url = catalogUrl.apply {
            addQueryParameter("p", page.toString())
            if (query.isNotBlank()) {
                addQueryParameter("q", query)
            }
            filters.filterIsInstance<UriFilter>().forEach { it.addTo(this) }
        }.build()

        return fetchCatalog(url)
    }

    override suspend fun getMangaByUrl(url: HttpUrl): SManga? {
        if (url.host != baseUrl.toHttpUrl().host) return null
        val slug = url.queryParameter("comic") ?: return null

        val manga = SManga.create().apply {
            this.url = "/index.php?comic=$slug"
        }
        return fetchMangaUpdate(manga, emptyList(), fetchDetails = true, fetchChapters = false).manga()
    }

    private suspend fun fetchCatalog(url: HttpUrl): MangasPage {
        val document = client.get(url, Fetch.DOCUMENT).asJsoup()

        val mangas = document.select("article.explore-card").mapNotNull { card ->
            val link = card.selectFirst("h2 a") ?: card.selectFirst("a.explore-cover") ?: return@mapNotNull null
            SManga.create().apply {
                title = link.text().trim()
                setUrlWithoutDomain(link.absUrl("href"))
                thumbnail_url = card.selectFirst("img")?.absUrl("src")
            }
        }

        val hasNextPage = document.selectFirst("nav.explore-pagination a[aria-label=\"Halaman berikutnya\"]") != null
        return MangasPage(mangas, hasNextPage)
    }

    // ======================= Details and Chapters ==========================
    override suspend fun fetchMangaUpdate(
        manga: SManga,
        chapters: List<SChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): SMangaUpdate {
        val document = client.get(baseUrl + manga.url, Fetch.DOCUMENT).asJsoup()
        return SMangaUpdate(
            manga = parseDetails(document, manga),
            chapters = parseChapters(document),
        )
    }

    private fun parseDetails(document: Document, manga: SManga): SManga = manga.apply {
        document.selectFirst("h1#series-title")?.text()?.takeIf { it.isNotBlank() }?.let { title = it }
        thumbnail_url = document.selectFirst("img.detail-cover")?.absUrl("src")

        val info = document.select("dl > div").mapNotNull { row ->
            val key = row.selectFirst("dt")?.text()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val value = row.selectFirst("dd")?.text()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            key to value
        }.toMap()

        author = info["Penulis"]
        status = when (info["Status"]) {
            "Berjalan" -> SManga.ONGOING
            "Tamat" -> SManga.COMPLETED
            "Hiatus" -> SManga.ON_HIATUS
            else -> SManga.UNKNOWN
        }

        genre = buildList {
            info["Format"]?.let { add(it) }
            addAll(document.select(".genres a").map { it.text() })
        }.filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")
            .takeIf { it.isNotBlank() }

        description = document.selectFirst("p.synopsis")?.text()
    }

    private fun parseChapters(document: Document): List<SChapter> = document.select("a.chapter-row").map { element ->
        SChapter.create().apply {
            setUrlWithoutDomain(element.absUrl("href"))
            name = element.selectFirst("strong")?.ownText()?.trim().orEmpty()
            date_upload = Instant.tryParse(element.selectFirst("time")?.attr("datetime"))
        }
    }

    // =============================== Pages ================================
    override suspend fun getPageList(chapter: SChapter): List<Page> {
        val chapterUrl = baseUrl + chapter.url
        val document = client.get(chapterUrl, Fetch.DOCUMENT).asJsoup()
        return document.select(".reading-pages img[data-reader-src]").mapIndexed { index, element ->
            val imageUrl = element.absUrl("data-source-src").ifBlank { element.absUrl("data-reader-src") }
            Page(index, chapterUrl, imageUrl)
        }
    }

    // ============================== Filters ===============================
    override val supportsFilterFetching: Boolean get() = true

    override suspend fun fetchFilterData(): JsonElement = client.get(catalogUrl.build(), Fetch.DOCUMENT).asJsoup()
        .select("input[name=\"genres[]\"]")
        .map { it.attr("value") }
        .filter { it.isNotBlank() }
        .distinct()
        .toJsonElement()

    override fun getFilterList(data: JsonElement?): FilterList {
        val genres = data?.parseAs<List<String>>().orEmpty()
        return FilterList(
            buildList {
                add(SortFilter())
                add(StatusFilter())
                add(FormatFilter())
                add(GroupFilter())
                add(AdaptationFilter())
                if (genres.isNotEmpty()) {
                    add(GenreFilter(genres.toTypedArray()))
                }
            },
        )
    }
}
