package com.rout.ext.id.kiryuu

import eu.kanade.tachiyomi.multisrc.natsuid.NatsuId
import okhttp3.OkHttpClient
import rout.annotation.Source
import rout.network.rateLimit

@Source
abstract class Kiryuu : NatsuId() {

    override fun OkHttpClient.Builder.configureClient() = rateLimit(4)

    override fun chapterListUrl(mangaId: String) = super.chapterListUrl(mangaId).newBuilder()
        .setQueryParameter("page", "1")
        .build()
}
