import com.android.build.api.dsl.LibraryExtension
import io.github.rout.gradle.api.dsl.RoutThemeExtension
import io.github.rout.gradle.internal.VALID_LIB_VERSIONS
import io.github.rout.gradle.internal.extensions.alias
import io.github.rout.gradle.internal.extensions.compileOnly
import io.github.rout.gradle.internal.extensions.implementation
import io.github.rout.gradle.internal.extensions.libs
import io.github.rout.gradle.internal.extensions.lintChecks
import io.github.rout.gradle.internal.extensions.plugins
import io.github.rout.gradle.internal.extensions.routlibs
import io.github.rout.gradle.internal.extensionsLib
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.dependencies

@Suppress("UNUSED")
class ThemePlugin : Plugin<Project> {
    override fun apply(target: Project): Unit = with(target) {
        plugins {
            alias(libs.plugins.android.library)
            alias(libs.plugins.kotlin.serialization)

            alias(routlibs.plugins.android.base)
            alias(routlibs.plugins.spotless)
        }

        val rout = extensions.create<RoutThemeExtension>("rout")

        android {
            namespace = "eu.kanade.tachiyomi.multisrc.${project.name}"

            sourceSets {
                named("main") {
                    manifest.srcFile("AndroidManifest.xml")
                    kotlin.directories.clear()
                    kotlin.directories.add("src")
                    res.directories.clear()
                    res.directories.add("res")
                    assets.directories.clear()
                    assets.directories.add("assets")
                }
            }
        }

        dependencies {
            compileOnly(libs.bundles.common)
            compileOnly(rout.libVersion.flatMap { libs.extensionsLib(it) })
            implementation(project(":core"))
            lintChecks(project(":lint-rules"))
        }

        afterEvaluate {
            val libVersionValue = rout.libVersion.get()
            check(libVersionValue in VALID_LIB_VERSIONS) {
                "libVersion $libVersionValue is not supported. Supported versions: $VALID_LIB_VERSIONS"
            }
        }
    }
}

private fun Project.android(block: LibraryExtension.() -> Unit) {
    extensions.configure(block)
}
