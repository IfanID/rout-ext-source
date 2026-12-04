import io.github.rout.gradle.api.ContentWarning

plugins {
    alias(routlibs.plugins.extension)
}

rout {
    name = "Kiryuu"
    versionCode = 52
    contentWarning = ContentWarning.MIXED
    libVersion = "1.6"
    theme = "natsuid"

    source {
        lang = "id"
        baseUrl = "https://v7.kiryuu.to"
        // Formerly "Kiryuu (WP Manga Stream)"
        id = 3639673976007021338L
    }
}
