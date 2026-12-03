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
 */
@Suppress("UNUSED")
class RepoPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        val extensionModules = subprojects.filter { it.path.count { c -> c == ':' } == 3 }

        val repoBaseUrl = providers.gradleProperty("repoBaseUrl").orElse("http://127.0.0.1:8000")
        val repoName = providers.gradleProperty("repoName").orElse("Rout Ext")
        val repoBadgeLabel = providers.gradleProperty("repoBadgeLabel").orElse("Ifan")
        val repoContact = providers.gradleProperty("repoContact").orElse("https://github.com/IfanID/rout-ext-source")
        val repoSigningKey = providers.gradleProperty("repoSigningKey").orElse(debugKeystoreFingerprint())
        // Repo ekstensi dipisah dari proyek sumber, default folder sebelahnya.
        val repoOut = providers.gradleProperty("repoOut")
            .map { file(it).absoluteFile }
            .getOrElse(layout.projectDirectory.dir("../rout-ext").asFile)

        tasks.register<GenerateExtensionRepoTask>("publishRepo") {
            group = "build"
            description = "Bangun index.json repo ekstensi + kumpulkan APK debug & ikon ke folder repo terpisah."
            dependsOn(extensionModules.map { "${it.path}:assembleDebug" })

            this.repoName.set(repoName)
            this.badgeLabel.set(repoBadgeLabel)
            this.contactWebsite.set(repoContact)
            this.baseUrl.set(repoBaseUrl)
            this.signingKey.set(repoSigningKey)

            extensionModules.forEach { module ->
                metadataFiles.from(module.layout.buildDirectory.file("rout-repo-info.json"))
                apkDirs.from(module.layout.buildDirectory.dir("outputs/apk/debug"))
                iconFiles.from(module.file("res/mipmap-xhdpi/ic_launcher.png"))
            }

            outputDir.set(repoOut)
        }
    }
}

private fun debugKeystoreFingerprint(): String = runCatching {
    val keystore = File(System.getProperty("user.home"), ".android/debug.keystore")
    if (!keystore.exists()) return ""
    val store = KeyStore.getInstance(keystore, "android".toCharArray())
    val cert = store.getCertificate(store.aliases().nextElement())
    MessageDigest.getInstance("SHA-256")
        .digest(cert.encoded)
        .joinToString("") { "%02x".format(it) }
}.getOrDefault("")
