plugins {
    alias(routlibs.plugins.multisrc)
}

rout {
    baseVersionCode = 1
    libVersion = "1.6"

    deeplink {
        path("/komik/..*")
    }
}
