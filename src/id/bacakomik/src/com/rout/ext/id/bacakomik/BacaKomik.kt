package com.rout.ext.id.bacakomik

import eu.kanade.tachiyomi.multisrc.komikindo.KomikIndo
import rout.annotation.Source

@Source
abstract class BacaKomik : KomikIndo() {
    override val mangaListPath = "daftar-komik"
}
