plugins {
    alias(routlibs.plugins.multisrc)
}

rout {
    baseVersionCode = 6
    libVersion = "1.6"

    deeplink {
        path("/comic/..*")
    }
}
