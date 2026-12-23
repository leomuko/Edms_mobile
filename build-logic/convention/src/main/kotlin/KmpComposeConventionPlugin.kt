import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.ExtensionAware
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.resources.ResourcesExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/** Adds Compose Multiplatform (runtime, foundation, Material 3, resources, previews) to a KMP library. */
class KmpComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("edms.kmp.library")
        pluginManager.apply("org.jetbrains.compose")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

        extensions.configure<KotlinMultiplatformExtension> {
            edmsAndroid {
                // Compose resources are packaged as Android assets/resources by the library plugin.
                androidResources { enable = true }
            }
            sourceSets.getByName("commonMain").dependencies {
                implementation(libs.library("compose-runtime"))
                implementation(libs.library("compose-foundation"))
                implementation(libs.library("compose-ui"))
                implementation(libs.library("compose-material3"))
                implementation(libs.library("compose-components-resources"))
                implementation(libs.library("compose-ui-tooling-preview"))
            }
        }

        // Lets IDE previews and `@Preview` rendering find the tooling without shipping it in release.
        dependencies.add("androidRuntimeClasspath", libs.library("compose-ui-tooling"))

        extensions.configure<ComposeExtension> {
            (this as ExtensionAware).extensions.getByType(ResourcesExtension::class.java).apply {
                packageOfResClass = "$androidNamespace.resources"
            }
        }
    }
}
