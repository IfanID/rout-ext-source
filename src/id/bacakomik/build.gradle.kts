import io.github.rout.gradle.api.ContentWarning

plugins {
    alias(routlibs.plugins.extension)
}

rout {
    name = "BacaKomik"
    versionCode = 4
    contentWarning = ContentWarning.SAFE
    libVersion = "1.6"
    theme = "komikindo"

    source {
        lang = "id"
        baseUrl = "https://bacakomik.my"
    }
}
