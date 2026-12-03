buildscript {
    dependencies {
        classpath(libs.kotlin.gradle)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.serialization) apply false

    alias(routlibs.plugins.spotless)
    alias(routlibs.plugins.repo)
}

val buildLogic: IncludedBuild = gradle.includedBuild("build-logic")
tasks {
    listOf("clean", "spotlessApply", "spotlessCheck").forEach { task ->
        named(task) {
            dependsOn(buildLogic.task(":$task"))
        }
    }
}

// Tiap modul ekstensi menaruh APK-nya di build/outputs/apk/debug milik modul
// masing-masing, jadi hasil build debug tersebar di src/<lang>/<modul>/build.
// Task ini membangun semua ekstensi sekaligus lalu menyalin APK-nya ke satu
// folder. Ubah tujuannya dengan -PapkOut=<direktori>, misalnya langsung ke
// storage HP: ./gradlew collectDebugApks -PapkOut=$HOME/sdcard/Documents/app/debug
val apkOut = providers.gradleProperty("apkOut")
    .map { file(it).absoluteFile }
    .orElse(layout.buildDirectory.dir("apk/debug").map { it.asFile })

// include(":src:id:komiku") sekaligus membuat proyek antara ":src" dan
// ":src:id", jadi hanya path sedalam tiga ruas yang benar-benar modul ekstensi.
val extensionModules = subprojects.filter { it.path.count { c -> c == ':' } == 3 }

val collectDebugApks by tasks.registering(Copy::class) {
    group = "build"
    description = "Build APK debug semua ekstensi lalu kumpulkan ke satu folder."
    dependsOn(extensionModules.map { "${it.path}:assembleDebug" })
    into(apkOut)
    extensionModules.forEach { module ->
        from(module.layout.buildDirectory.dir("outputs/apk/debug")) { include("*.apk") }
    }
}
