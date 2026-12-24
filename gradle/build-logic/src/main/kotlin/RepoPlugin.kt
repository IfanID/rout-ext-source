import io.github.rout.gradle.tasks.GenerateExtensionRepoTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.register
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest

/**
 * Plugin root yang mendaftarkan task `publishRepo`: membangun `index.json` repo
 * ekstensi + mengumpulkan APK dan ikon ke folder terpisah (default `../rout-ext`,
 * ubah dengan `-PrepoOut=<direktori>`).
 *
 * Lokasi host diatur lewat `-PrepoBaseUrl=<url>` (default `http://127.0.0.1:8000`
 * untuk pengujian lokal). `-PrepoSigningKey` bisa menimpa sidik sertifikat.
 *
 * APK yang dikumpulkan adalah varian release. Agar bertanda tangan kunci rilis,
 * letakkan `signingkey.jks` di root proyek dan set `KEY_STORE_PASSWORD`,
 * `ALIAS`, serta `KEY_PASSWORD`; tanpa itu release ikut ditandatangani debug.
 */
@Suppress("UNUSED")
class RepoPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        val extensionModules = subprojects.filter { it.path.count { c -> c == ':' } == 3 }

        val repoBaseUrl = providers.gradleProperty("repoBaseUrl").orElse("http://127.0.0.1:8000")
        val repoName = providers.gradleProperty("repoName").orElse("Rout Ext")
        val repoBadgeLabel = providers.gradleProperty("repoBadgeLabel").orElse("Ifan")
        val repoContact = providers.gradleProperty("repoContact").orElse("https://github.com/IfanID/rout-ext-source")
        val repoSigningKey = providers.gradleProperty("repoSigningKey")
            .orElse(certificateFingerprint(target, target.file("signingkey.jks")))
        // Repo ekstensi dipisah dari proyek sumber, default folder sebelahnya.
        val repoOut = providers.gradleProperty("repoOut")
            .map { file(it).absoluteFile }
            .getOrElse(layout.projectDirectory.dir("../rout-ext").asFile)

        tasks.register<GenerateExtensionRepoTask>("publishRepo") {
            group = "build"
            description = "Bangun index.json repo ekstensi + kumpulkan APK release & ikon ke folder repo terpisah."
            dependsOn(extensionModules.map { "${it.path}:assembleRelease" })

            this.repoName.set(repoName)
            this.badgeLabel.set(repoBadgeLabel)
            this.contactWebsite.set(repoContact)
            this.baseUrl.set(repoBaseUrl)
            this.signingKey.set(repoSigningKey)
            this.repoIcon.set(target.layout.projectDirectory.file("repo/rout-ext.png"))

            extensionModules.forEach { module ->
                metadataFiles.from(module.layout.buildDirectory.file("rout-source-info.json"))
                apkDirs.from(module.layout.buildDirectory.dir("outputs/apk/release"))
                iconFiles.from(module.file("res/mipmap-xhdpi/ic_launcher.png"))
            }

            outputDir.set(repoOut)
        }
    }
}

private fun certificateFingerprint(project: Project, signingKeystore: File): String {
    val (keystore, password) = if (signingKeystore.exists()) {
        val password = project.providers.environmentVariable("KEY_STORE_PASSWORD").orNull
        check(!password.isNullOrBlank()) {
            "signingkey.jks ditemukan, tetapi KEY_STORE_PASSWORD belum diset"
        }
        signingKeystore to password
    } else {
        val debugKeystore = File(System.getProperty("user.home"), ".android/debug.keystore")
        if (!debugKeystore.exists()) return ""
        debugKeystore to "android"
    }

    return runCatching {
        val store = KeyStore.getInstance(keystore, password.toCharArray())
        val cert = store.getCertificate(store.aliases().nextElement())
        MessageDigest.getInstance("SHA-256")
            .digest(cert.encoded)
            .joinToString("") { "%02x".format(it) }
    }.getOrDefault("")
}
