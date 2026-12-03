dependencyResolutionManagement {
    @Suppress("UnstableApiUsage")
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    versionCatalogs {
        create("libs") {
            from(files("../libs.versions.toml"))
        }
        create("routlibs") {
            from(files("../routlibs.versions.toml"))
        }
    }
}

rootProject.name = "build-logic"
