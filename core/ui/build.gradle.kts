plugins { id("edms.kmp.compose") }

kotlin {
    sourceSets.commonMain.dependencies {
        implementation(projects.core.common)
        implementation(projects.core.domain)
        implementation(projects.core.designsystem)
        implementation(projects.core.navigation)
        implementation(projects.core.platform)
        implementation(libs.koin.compose)
        implementation(libs.kotlinx.coroutines.core)
        implementation(libs.kotlinx.datetime)
        implementation(libs.lifecycle.runtime.compose)
    }
}
