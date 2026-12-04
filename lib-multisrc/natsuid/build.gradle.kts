plugins {
    alias(routlibs.plugins.multisrc)
}

rout {
    baseVersionCode = 9
    libVersion = "1.6"

    deeplink {
        path("/manga/..*")
    }
}
