package com.rout.ext.id.soulscans

import eu.kanade.tachiyomi.multisrc.loneseal.LoneSeal
import rout.annotation.Source

@Source
abstract class SoulScans : LoneSeal() {
    override val includeProjectOnlyFilter = true
    override val apiUrl get() = "$baseUrl/api"
}
