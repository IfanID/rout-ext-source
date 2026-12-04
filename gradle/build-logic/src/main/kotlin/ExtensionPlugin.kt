import com.android.build.api.artifact.ScopedArtifact
import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.ScopedArtifacts
import com.android.build.gradle.tasks.PackageAndroidArtifact
import com.google.devtools.ksp.gradle.KspExtension
import io.github.rout.gradle.api.DeeplinkFilter
import io.github.rout.gradle.api.dsl.ExtensionDeeplink
import io.github.rout.gradle.api.dsl.RoutExtension
import io.github.rout.gradle.api.dsl.RoutThemeExtension
import io.github.rout.gradle.internal.ExtensionMetadata
import io.github.rout.gradle.internal.ResolvedSource
import io.github.rout.gradle.internal.SourceMetadata
import io.github.rout.gradle.internal.VALID_LIB_VERSIONS
import io.github.rout.gradle.internal.configureRuntimeConsumer
import io.github.rout.gradle.internal.extensions.alias
import io.github.rout.gradle.internal.extensions.compileOnly
import io.github.rout.gradle.internal.extensions.implementation
import io.github.rout.gradle.internal.extensions.ksp
import io.github.rout.gradle.internal.extensions.libs
import io.github.rout.gradle.internal.extensions.lintChecks
import io.github.rout.gradle.internal.extensions.plugins
import io.github.rout.gradle.internal.extensions.routlibs
import io.github.rout.gradle.internal.extensions.testImplementation
import io.github.rout.gradle.internal.extensionsLib
import io.github.rout.gradle.internal.toMetadata
import io.github.rout.gradle.tasks.ComputeContentHashTask
import io.github.rout.gradle.tasks.CreateExtensionJarTask
import io.github.rout.gradle.tasks.GenerateManifestTask
import io.github.rout.gradle.tasks.GenerateSourceInfoTask
import io.github.rout.gradle.tasks.SignExtensionJarTask
import kotlinx.serialization.json.Json
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.type.ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.findByType
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.property
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType

@Suppress("UNUSED")
class ExtensionPlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        plugins {
            alias(libs.plugins.android.application)
            alias(libs.plugins.kotlin.serialization)
            alias(libs.plugins.ksp)

            alias(routlibs.plugins.android.base)
            alias(routlibs.plugins.spotless)
        }

        val rout = extensions.create<RoutExtension>("rout")
        val dirSuffix = "${project.parent?.name}.${project.name}"
        val pkgName = rout.pkgName.orElse(dirSuffix)

        android {
            namespace = "com.rout.ext"

            sourceSets {
                named("main") {
                    manifest.srcFile(rootProject.file("common/AndroidManifest.xml"))
                    java.directories.clear()
                    java.directories.add("src")
                    kotlin.directories.clear()
                    kotlin.directories.add("src")
                    res.directories.clear()
                    res.directories.add("res")
                    assets.directories.clear()
                    assets.directories.add("assets")
                }
                named("test") {
                    kotlin.directories.clear()
                    kotlin.directories.add("test")
                    resources.directories.clear()
                    resources.directories.add("test-resources")
                }
            }

            testOptions {
                unitTests.isReturnDefaultValues = true
            }

            lint {
                checkReleaseBuilds = false
            }

            signingConfigs {
                create("release") {
                    storeFile = rootProject.file("signingkey.jks")
                    storePassword = providers.environmentVariable("KEY_STORE_PASSWORD").orNull
                    keyAlias = providers.environmentVariable("ALIAS").orNull
                    keyPassword = providers.environmentVariable("KEY_PASSWORD").orNull
                }
            }

            buildTypes {
                named("release") {
                    signingConfig = if (rootProject.file("signingkey.jks").exists()) {
                        signingConfigs.getByName("release")
                    } else {
                        signingConfigs.getByName("debug")
                    }
                    isMinifyEnabled = true
                    proguardFiles(rootProject.file("common/proguard-rules.pro"))
                    @Suppress("UnstableApiUsage")
                    vcsInfo.include = false
                }

                // Paket debug dibedakan agar bisa terpasang berdampingan dengan ekstensi
                // rilis dari repo, sama seperti applicationIdSuffix di app rout.
                named("debug") {
                    applicationIdSuffix = ".dev"
                }
            }

            dependenciesInfo {
                includeInApk = false
            }

            buildFeatures {
                buildConfig = true
            }

            packaging {
                resources.excludes.add("kotlin-tooling-metadata.json")
            }
        }

        val themeExtension = rout.theme.map { themeName ->
            evaluationDependsOn(":lib-multisrc:$themeName").extensions.findByType<RoutThemeExtension>()
                ?: throw AssertionError("Theme project :lib-multisrc:$themeName must apply rout.plugins.multisrc")
        }

        val versionCodeProvider = themeExtension.flatMap { themeRout ->
            val themeLib = themeRout.libVersion.get()
            val extLib = rout.libVersion.get()
            check(themeLib == extLib) {
                "Multisrc libVersion ($themeLib) and extension libVersion ($extLib) must match."
            }
            themeRout.baseVersionCode.zip(rout.versionCode) { base, ext -> base + ext }
        }.orElse(rout.versionCode)

        val versionNameProvider = rout.libVersion.flatMap { libVersion ->
            check(libVersion in VALID_LIB_VERSIONS) {
                "libVersion $libVersion is not supported. Supported versions: $VALID_LIB_VERSIONS"
            }
            versionCodeProvider.map { "$libVersion.$it" }
        }

        val androidVersionCodeProvider = rout.libVersion.flatMap { libVersion ->
            versionCodeProvider.map { versionCode ->
                libVersion.split(".").joinToString("") { it.padStart(2, '0') }.toInt().times(1000) + versionCode
            }
        }

        configureRuntimeConsumer(provider { "com.rout.ext.$dirSuffix" })

        val themeDeeplinks = themeExtension
            .flatMap { it.deeplinks }
            .orElse(emptyList())

        val defaultHostsProvider = rout.sources.map { sources ->
            sources.flatMap { it.resolvedBaseUrl.get().allUrls() }.mapNotNull(::extractHost)
        }

        val deeplinksProvider = rout.deeplinks
            .zip(themeDeeplinks) { local, theme -> local + theme }
            .zip(defaultHostsProvider) { specs, defaultHosts ->
                specsToFilters(specs, defaultHosts)
            }

        val manifestTask = tasks.register<GenerateManifestTask>("generateExtensionManifest") {
            this.filters.set(deeplinksProvider)
            this.extensionName.set(rout.name)
            this.contentWarning.set(rout.contentWarning)
            this.extensionLib.set(rout.libVersion)
        }

        val sourceInfoTask = tasks.register<GenerateSourceInfoTask>("generateSourceInfo") {
            this.outputFile.set(layout.buildDirectory.file("rout-source-info.json"))
        }
        // Metadata repo dipakai build debug (index.json). Tanpa content hash karena
        // task hash itu hanya dibuat untuk varian release, jadi jangan ditarik ke debug.
        val repoInfoTask = tasks.register<GenerateSourceInfoTask>("generateRepoInfo") {
            this.outputFile.set(layout.buildDirectory.file("rout-repo-info.json"))
        }
        val contentHash = objects.property<String>()

        val proguardConfiguration = configurations.create("proguard") {
            isCanBeConsumed = false
            isCanBeResolved = true
        }
        dependencies { add("proguard", libs.proguard) }

        val providedClasspath = configurations.create("extensionProvidedClasspath") {
            isCanBeConsumed = false
            isCanBeResolved = true
            extendsFrom(configurations.getByName("compileOnly"))
        }

        val signingConfig = extensions.getByType(ApplicationExtension::class.java).signingConfigs
            .getByName(if (rootProject.file("signingkey.jks").exists()) "release" else "debug")

        androidComponents {
            val bootClasspath = sdkComponents.bootClasspath

            finalizeDsl {
                val suffix = pkgName.get()
                check(APPLICATION_ID_SUFFIX_REGEX.matches(suffix)) {
                    "pkgName '$suffix' is invalid. Expected dot-separated alphanumeric segments (e.g. '$dirSuffix')."
                }
                it.defaultConfig.applicationIdSuffix = suffix
            }

            onVariants { variant ->
                val variantName = variant.name.replaceFirstChar { it.uppercase() }

                variant.sources.manifests.addStaticManifestFile("AndroidManifest.xml")
                variant.sources.manifests.addGeneratedManifestFile(manifestTask) { it.outputFile }

                val filenameProvider = versionNameProvider.map { "rout-${pkgName.get()}-v$it" }

                variant.outputs.forEach { output ->
                    output.versionCode.set(androidVersionCodeProvider)
                    output.versionName.set(versionNameProvider)
                    @Suppress("UnstableApiUsage")
                    output.outputFileName.set(filenameProvider.map { "$it.apk" })
                }

                if (variant.buildType == "release") {
                    val externalLibs = providedClasspath.incoming.artifactView {
                        attributes.attribute(ARTIFACT_TYPE_ATTRIBUTE, "android-classes-jar")
                    }.files

                    val createTask = tasks.register<CreateExtensionJarTask>("create${variantName}ExtensionJar") {
                        libraryClasspath.from(externalLibs, bootClasspath)
                        proguardConfigFile.set(layout.buildDirectory.file("outputs/mapping/${variant.name}/configuration.txt"))
                        manifestFile.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                        apkDir.set(variant.artifacts.get(SingleArtifact.APK))
                        proguardClasspath.from(proguardConfiguration)
                        outputJar.set(layout.buildDirectory.file("intermediates/extension_jar/${variant.name}/unsigned.jar"))
                    }

                    variant.artifacts.forScope(ScopedArtifacts.Scope.ALL)
                        .use(createTask)
                        .toGet(
                            ScopedArtifact.CLASSES,
                            CreateExtensionJarTask::jars,
                            CreateExtensionJarTask::dirs,
                        )

                    val signTask = tasks.register<SignExtensionJarTask>("sign${variantName}ExtensionJar") {
                        inputJar.set(createTask.flatMap { it.outputJar })
                        signingConfig.storeFile?.let { keystore.from(it) }
                        storePassword.set(signingConfig.storePassword.orEmpty())
                        keyAlias.set(signingConfig.keyAlias.orEmpty())
                        keyPassword.set(signingConfig.keyPassword.orEmpty())
                        minSdkVersion.set(project.routlibs.versions.android.sdk.min.map { it.toInt() })
                        outputJar.set(layout.buildDirectory.file(filenameProvider.map { "outputs/jar/${variant.name}/$it.jar" }))
                    }

                    val contentHashTask = tasks.register<ComputeContentHashTask>("compute${variantName}ContentHash") {
                        apkDir.set(variant.artifacts.get(SingleArtifact.APK))
                        extensionJar.set(createTask.flatMap { it.outputJar })
                        manifestFile.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
                        outputFile.set(layout.buildDirectory.file("intermediates/content_hash/${variant.name}/hash.txt"))
                    }
                    contentHash.set(contentHashTask.flatMap { it.outputFile }.map { it.asFile.readText() })

                    tasks.matching { it.name == "assemble$variantName" }
                        .configureEach { dependsOn(signTask) }
                }
            }
        }

        dependencies {
            addProvider("implementation", rout.theme.map { project(":lib-multisrc:$it") })
            implementation(project(":core"))
            compileOnly(libs.bundles.common)
            compileOnly(rout.libVersion.flatMap { libs.extensionsLib(it) })
            ksp(project(":compiler"))
            lintChecks(project(":lint-rules"))

            testImplementation(libs.bundles.common)
            testImplementation(rout.libVersion.flatMap { libs.extensionsLib(it) })
            testImplementation(libs.junit)
        }

        afterEvaluate {
            val specs = rout.sources.get()
            check(specs.isNotEmpty()) { "At least one source { } block is required" }

            val extName = rout.name.get()
            val resolvedSources = specs.map { spec ->
                val name = spec.name.orElse(extName).get()
                val lang = spec.lang.get()
                val baseUrl = spec.resolvedBaseUrl.get().toMetadata()

                val id = spec.id.orElse(
                    providers.provider {
                        computeSourceId(name, lang, spec.versionId.orElse(1).get())
                    },
                ).get()
                ResolvedSource(name, lang, id, baseUrl)
            }
            val translationsFile = project(":core").projectDir.resolve("translations/strings.json")
            extensions.configure<KspExtension> {
                arg("rout_sources", Json.encodeToString<List<ResolvedSource>>(resolvedSources))
                arg("rout_translations", translationsFile.absolutePath)
            }
            tasks.matching { it.name.startsWith("ksp") }.configureEach {
                inputs.file(translationsFile)
            }

            val packageName = "com.rout.ext.${pkgName.get()}"
            val sourceInfos = resolvedSources.map { source ->
                SourceMetadata(
                    id = source.id,
                    name = source.name,
                    lang = source.lang,
                    baseUrl = source.baseUrl.defaultUrl,
                    mirrorUrls = source.baseUrl.mirrors.map { it.url },
                )
            }
            // Proto rout.gradle.api.ContentWarning: UNSPECIFIED=0, SAFE=1, MIXED=2, NSFW=3 (enum ordinal + 1).
            val contentWarningOrdinal = rout.contentWarning.get().ordinal + 1
            val libVersionValue = rout.libVersion.get()

            val emptyContentHash = providers.provider { "" }
            fun metadataJson(hash: Provider<String>) = androidVersionCodeProvider
                .zip(versionNameProvider, ::Pair)
                .zip(hash) { (code, name), contentHashValue ->
                    Json.encodeToString(
                        ExtensionMetadata(
                            // Always the module directory (e.g. "en.example"), even when pkgName
                            // is overridden - the publish pipeline derives the icon path from it.
                            module = dirSuffix,
                            theme = rout.theme.orNull,
                            packageName = packageName,
                            name = extName,
                            versionCode = code,
                            versionName = name,
                            extensionLib = libVersionValue,
                            contentWarning = contentWarningOrdinal,
                            sources = sourceInfos,
                            contentHash = contentHashValue,
                        ),
                    )
                }

            sourceInfoTask.configure { content.set(metadataJson(contentHash)) }
            tasks.named("assembleRelease").configure { dependsOn(sourceInfoTask) }

            repoInfoTask.configure { content.set(metadataJson(emptyContentHash)) }
            tasks.named("assembleDebug").configure { dependsOn(repoInfoTask) }

            tasks.withType<PackageAndroidArtifact>().configureEach {
                createdBy.set("")
                doFirst {
                    appMetadata.asFile.orNull?.writeText("")
                }
            }
        }
    }
}

private val APPLICATION_ID_SUFFIX_REGEX = Regex("""^\w+(\.\w+)+$""")

private fun computeSourceId(name: String, lang: String, versionId: Int = 1): Long {
    val key = "${name.lowercase()}/$lang/$versionId"
    val bytes = java.security.MessageDigest.getInstance("MD5").digest(key.toByteArray())
    return (0..7).map { bytes[it].toLong() and 0xff }
        .reduce { acc, l -> (acc shl 8) or l } and Long.MAX_VALUE
}

private fun extractHost(url: String): String? = url.split("://").getOrNull(1)?.split("/")?.first()?.takeIf { it.isNotEmpty() }

private fun specsToFilters(specs: List<ExtensionDeeplink>, defaultHosts: List<String>): List<DeeplinkFilter> = specs.mapNotNull { spec ->
    val hosts = spec.hosts.getOrElse(emptyList()).ifEmpty { defaultHosts }
    val paths = spec.pathPatterns.getOrElse(emptyList())
    if (paths.isNotEmpty()) {
        check(hosts.isNotEmpty()) {
            "deeplink has path patterns but no host could be resolved — set a source baseUrl or specify host() explicitly"
        }
        DeeplinkFilter(hosts, paths)
    } else {
        null
    }
}

private fun Project.android(block: ApplicationExtension.() -> Unit) {
    extensions.configure(block)
}

private fun Project.androidComponents(block: ApplicationAndroidComponentsExtension.() -> Unit) {
    extensions.configure(block)
}
