import io.github.rout.gradle.api.ContentWarning

plugins {
    alias(routlibs.plugins.extension)
}

rout {
    name = "Komiku"
    versionCode = 4
    contentWarning = ContentWarning.SAFE
    libVersion = "1.6"

    source {
        lang = "id"
        baseUrl = "https://komiku.org"
    }

    deeplink {
        path("/manga/..*")
    }
}
