package io.github.rout.gradle.internal

import com.android.build.api.variant.AndroidComponentsExtension
import io.github.rout.gradle.api.dsl.RoutRuntimeExtension
import io.github.rout.gradle.internal.extensions.libs
import io.github.rout.gradle.tasks.GenerateRuntimeSourcesTask
import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType

private val MODULE_NAME = Regex("^[a-z][a-z0-9]*$")

internal fun checkRuntimeModule(module: String, api: Int) {
    check(MODULE_NAME.matches(module)) {
        "Runtime module '$module' must be lowercase letters and digits: it names the package rout.runtime.$module"
    }
    check(api >= 1) { "Runtime module '$module': API levels start at 1, got $api" }
}

/**
 * Adds `routRuntime { requires(...) }` to a lib, theme or extension and generates its
 * `RuntimeModules` object in [packageName].
 */
internal fun Project.configureRuntimeConsumer(packageName: Provider<String>) {
    val runtime = extensions.create<RoutRuntimeExtension>("routRuntime")
    val task = tasks.register<GenerateRuntimeSourcesTask>("generateRuntimeSources") {
        this.packageName.set(packageName)
        requires.set(runtime.requires)
        outputDir.set(layout.buildDirectory.dir("generated/source/routRuntime"))
    }

    extensions.getByType(AndroidComponentsExtension::class.java).onVariants { variant ->
        if (runtime.requires.get().isNotEmpty()) {
            checkDependsOnRuntimeContract()
            variant.sources.kotlin?.addGeneratedSourceDirectory(task, GenerateRuntimeSourcesTask::outputDir)
        }
    }
}

/**
 * The generated code calls `rout.lib.runtime`, which rout/runtime publishes as its `contract`
 * artifact. Its `api-<module>` artifacts bring the contract along, so either one written in the build
 * file will do.
 */
private fun Project.checkDependsOnRuntimeContract() {
    val group = libs.rout.runtime.contract.get().module.group
    val declared = listOf("api", "implementation")
        .mapNotNull { configurations.findByName(it) }
        .flatMap { it.dependencies.withType<ExternalModuleDependency>() }
        .any { it.group == group }
    check(declared) {
        "$path uses the Rout Runtime: add implementation(libs.rout.runtime.contract) to its dependencies"
    }
}
