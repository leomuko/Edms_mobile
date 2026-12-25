import com.android.build.api.dsl.KotlinMultiplatformAndroidLibraryTarget
import org.gradle.api.Project
import org.gradle.api.artifacts.MinimalExternalModuleDependency
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.library(alias: String): Provider<MinimalExternalModuleDependency> =
    findLibrary(alias).orElseThrow { IllegalStateException("Missing library alias '$alias' in libs.versions.toml") }

/** `:feature:workspace-tools` becomes `com.edmsplus.mobile.feature.workspacetools`. */
internal val Project.androidNamespace: String
    get() = "com.edmsplus.mobile." + path.removePrefix(":")
        .split(':')
        .joinToString(".") { it.replace("-", "") }

/** The Android target that the AGP KMP library plugin registers on the `kotlin` extension as `android`. */
internal fun KotlinMultiplatformExtension.edmsAndroid(configure: KotlinMultiplatformAndroidLibraryTarget.() -> Unit) {
    val target = (this as ExtensionAware).extensions.getByName("android") as KotlinMultiplatformAndroidLibraryTarget
    target.configure()
}
