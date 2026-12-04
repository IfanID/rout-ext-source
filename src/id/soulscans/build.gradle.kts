import io.github.rout.gradle.api.ContentWarning

plugins {
    alias(routlibs.plugins.extension)
}

rout {
    name = "Soul Scans"
    versionCode = 3
    contentWarning = ContentWarning.SAFE
    libVersion = "1.6"
    theme = "loneseal"

    source {
        baseUrl = "https://s2.soulscans.fit"
        lang = "id"
    }
}
