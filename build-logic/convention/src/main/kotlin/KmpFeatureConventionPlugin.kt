import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

/**
 * A feature module: Compose, serialization, Koin, lifecycle, Navigation 3 and the shared `core:*` modules.
 * Features never depend on one another and never on `core:data-fake`; the build fails if one does.
 */
class KmpFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("edms.kmp.compose")
        pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
        enforceFeatureBoundaries()

        extensions.configure<KotlinMultiplatformExtension> {
            sourceSets.getByName("commonMain").dependencies {
                implementation(project(":core:common"))
                implementation(project(":core:domain"))
                implementation(project(":core:designsystem"))
                implementation(project(":core:navigation"))
                implementation(project(":core:platform"))
                implementation(project(":core:ui"))

                implementation(libs.library("kotlinx-coroutines-core"))
                implementation(libs.library("kotlinx-serialization-json"))
                implementation(libs.library("kotlinx-datetime"))
                implementation(libs.library("koin-core"))
                implementation(libs.library("koin-compose"))
                implementation(libs.library("koin-compose-viewmodel"))
                implementation(libs.library("lifecycle-viewmodel-compose"))
                implementation(libs.library("lifecycle-runtime-compose"))
                implementation(libs.library("navigation3-ui"))
            }
            sourceSets.getByName("commonTest").dependencies {
                implementation(libs.library("turbine"))
            }
        }
    }

    private fun Project.enforceFeatureBoundaries() {
        val feature = path
        configurations.configureEach {
            dependencies.withType<ProjectDependency>().configureEach {
                val isOtherFeature = path.startsWith(":feature:") && path != feature
                // The demo controls exist to drive the dummy data, and only the demo flavor links them.
                val isDummyData = path == ":core:data-fake" && feature != ":feature:demo"
                if (isOtherFeature || isDummyData) {
                    throw GradleException(
                        "$feature must not depend on $path. Go through core:navigation or core:domain instead; " +
                            "see docs/architecture.md.",
                    )
                }
            }
        }
    }
}
