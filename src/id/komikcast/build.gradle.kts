import io.github.rout.gradle.api.ContentWarning

plugins {
    alias(routlibs.plugins.extension)
}

rout {
    name = "Komikcast"
    versionCode = 1
    contentWarning = ContentWarning.MIXED
    libVersion = "1.6"

    source {
        lang = "id"
        baseUrl = "https://v2.komikcast.ac"
    }
}
