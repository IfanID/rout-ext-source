package io.github.rout.gradle.tasks

import io.github.rout.gradle.internal.ExtensionMetadata
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.security.MessageDigest

/**
 * Menyusun `index.json` repo ekstensi (format Mihon/Komikku) dari metadata tiap
 * modul, lalu menyalin APK dan ikonnya ke folder output. `badgeLabel` di sini yang
 * membuat Komikku menampilkan `@Ifan` dan menghapus tanda USANG pada ekstensi terpasang.
 */
@CacheableTask
abstract class GenerateExtensionRepoTask : DefaultTask() {
    @get:Input
    abstract val repoName: Property<String>

    @get:Input
    abstract val badgeLabel: Property<String>

    /** Sidik SHA-256 sertifikat APK; dipakai Komikku untuk memverifikasi repo. */
    @get:Input
    abstract val signingKey: Property<String>

    /** URL dasar host repo, dipakai membentuk apkUrl/iconUrl absolut. */
    @get:Input
    abstract val baseUrl: Property<String>

    @get:Input
    abstract val contactWebsite: Property<String>

    /** Ikon repo ekstensi yang ditampilkan di daftar Tempat ekstensi. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val repoIcon: RegularFileProperty

    /** `rout-source-info.json` per modul ekstensi. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val metadataFiles: ConfigurableFileCollection

    /** Folder APK release per modul; hanya sebagai input agar task ikut dijalankan ulang. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val apkDirs: ConfigurableFileCollection

    /** Ikon xhdpi per modul; hanya sebagai input agar task ikut dijalankan ulang. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val iconFiles: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val json = Json {
            ignoreUnknownKeys = true
            prettyPrint = true
        }
        val out = outputDir.get().asFile
        val apkOut = File(out, "apk").apply { mkdirs() }
        val iconOut = File(out, "icon").apply { mkdirs() }
        val base = baseUrl.get().trimEnd('/')
        val repoIconFile = repoIcon.get().asFile
        repoIconFile.copyTo(File(iconOut, repoIconFile.name), overwrite = true)
        // URL ikon diberi sidik isi berkas agar cache klien tidak menahan ikon lama saat berkas diganti
        val repoIconVersion = MessageDigest.getInstance("SHA-256")
            .digest(repoIconFile.readBytes())
            .take(4)
            .joinToString("") { "%02x".format(it.toInt() and 0xFF) }

        val index = buildJsonObject {
            put("name", repoName.get())
            put("badgeLabel", badgeLabel.get())
            put("signingKey", signingKey.get())
            put("iconUrl", "$base/icon/${repoIconFile.name}?v=$repoIconVersion")
            putJsonObject("contact") {
                put("website", contactWebsite.get())
                put("discord", JsonNull)
            }
            putJsonObject("extensionList") {
                putJsonArray("extensions") {
                    metadataFiles.files.sortedBy { it.path }.forEach { metadataFile ->
                        if (!metadataFile.exists()) {
                            logger.warn("Lewati ${metadataFile.path}: metadata belum ada")
                            return@forEach
                        }
                        val metadata = json.decodeFromString<ExtensionMetadata>(metadataFile.readText())
                        // Struktur: <modul>/build/rout-source-info.json, jadi modul diturunkan dari path.
                        val buildDir = metadataFile.parentFile
                        val moduleDir = buildDir.parentFile
                        val key = "${moduleDir.parentFile.name}.${moduleDir.name}"

                        val apkFile = File(buildDir, "outputs/apk/release")
                            .listFiles { f -> f.isFile && f.name.endsWith(".apk") }
                            ?.singleOrNull()
                        if (apkFile == null) {
                            logger.warn("Lewati $key: APK release tidak ditemukan")
                            return@forEach
                        }

                        apkFile.copyTo(File(apkOut, apkFile.name), overwrite = true)
                        File(moduleDir, "res/mipmap-xhdpi/ic_launcher.png")
                            .takeIf { it.exists() }
                            ?.copyTo(File(iconOut, "$key.png"), overwrite = true)

                        addJsonObject {
                            put("name", metadata.name)
                            put("packageName", metadata.packageName)
                            putJsonObject("resources") {
                                put("apkUrl", "$base/apk/${apkFile.name}")
                                put("iconUrl", "$base/icon/$key.png")
                            }
                            put("extensionLib", metadata.extensionLib)
                            put("versionCode", metadata.versionCode.toString())
                            put("versionName", metadata.versionName)
                            put("contentWarning", CONTENT_WARNING[metadata.contentWarning] ?: "CONTENT_WARNING_UNSPECIFIED")
                            putJsonArray("sources") {
                                metadata.sources.forEach { source ->
                                    addJsonObject {
                                        put("id", source.id.toString())
                                        put("name", source.name)
                                        put("language", source.lang)
                                        put("homeUrl", source.baseUrl)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        val indexFile = File(out, "index.json")
        indexFile.writeText(json.encodeToString(JsonElement.serializer(), index))
        logger.lifecycle("Repo ekstensi ditulis: ${indexFile.absolutePath}")
    }
}

// Harus sejalan dengan ordinal ContentWarning di ExtensionPlugin (SAFE=1, MIXED=2, NSFW=3).
private val CONTENT_WARNING = mapOf(
    1 to "CONTENT_WARNING_SAFE",
    2 to "CONTENT_WARNING_MIXED",
    3 to "CONTENT_WARNING_NSFW",
)
