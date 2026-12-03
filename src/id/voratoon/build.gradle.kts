import io.github.rout.gradle.api.ContentWarning

plugins {
    alias(routlibs.plugins.extension)
}

rout {
    name = "VoraToon"
    versionCode = 92
    contentWarning = ContentWarning.SAFE
    libVersion = "1.6"

    deeplink {
        path("/series/..*")
    }

    source {
        lang = "id"
        baseUrl {
            custom("https://voratoon.co")
        }
        id = 972717448578983812L
    }
}
