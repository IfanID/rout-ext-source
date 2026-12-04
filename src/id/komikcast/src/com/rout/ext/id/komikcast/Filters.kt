package com.rout.ext.id.komikcast

import eu.kanade.tachiyomi.source.model.Filter
import okhttp3.HttpUrl

interface UriFilter {
    fun addTo(builder: HttpUrl.Builder)
}

open class UriSelectFilter(
    name: String,
    private val param: String,
    private val options: Array<Pair<String, String>>,
) : Filter.Select<String>(name, options.map { it.first }.toTypedArray()),
    UriFilter {
    override fun addTo(builder: HttpUrl.Builder) {
        options[state].second.takeIf { it.isNotEmpty() }?.let { builder.addQueryParameter(param, it) }
    }
}

class SortFilter :
    UriSelectFilter(
        "Urutan",
        "sort",
        arrayOf(
            Pair("Update terbaru", "updated"),
            Pair("Komik terbaru", "new"),
            Pair("Bookmark terbanyak", "bookmarks"),
            Pair("Terpopuler", "popular"),
            Pair("Rating tertinggi", "rating"),
            Pair("Judul A-Z", "title"),
        ),
    )

class StatusFilter :
    UriSelectFilter(
        "Status",
        "status",
        arrayOf(
            Pair("Semua", ""),
            Pair("Berjalan", "Berjalan"),
            Pair("Tamat", "Tamat"),
            Pair("Hiatus", "Hiatus"),
        ),
    )

class FormatFilter :
    UriSelectFilter(
        "Format",
        "type",
        arrayOf(
            Pair("Semua", ""),
            Pair("Manhwa", "Manhwa"),
            Pair("Manhua", "Manhua"),
            Pair("Manga", "Manga"),
        ),
    )

class GroupFilter :
    UriSelectFilter(
        "Jenis rilis",
        "group",
        arrayOf(
            Pair("Semua", ""),
            Pair("Project (belum tersedia)", "project"),
            Pair("Mirror (belum tersedia)", "mirror"),
        ),
    )

class AdaptationFilter :
    UriSelectFilter(
        "Adaptasi anime",
        "adaptation",
        arrayOf(
            Pair("Semua", ""),
            Pair("Sudah dianimasikan (belum tersedia)", "animated"),
            Pair("Belum dianimasikan (belum tersedia)", "unanimated"),
        ),
    )

class GenreOption(name: String) : Filter.CheckBox(name)

class GenreFilter(genres: Array<String>) :
    Filter.Group<GenreOption>(
        "Genre",
        genres.map { GenreOption(it) },
    ),
    UriFilter {
    override fun addTo(builder: HttpUrl.Builder) {
        state.filter { it.state }.forEach { builder.addQueryParameter("genres[]", it.name) }
    }
}
