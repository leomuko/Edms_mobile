plugins { id("edms.kmp.compose") }

kotlin {
    sourceSets.commonMain.dependencies {
        api(libs.compose.runtime)
        api(libs.compose.foundation)
        api(libs.compose.material3)
        api(libs.compose.ui)
        api(libs.compose.components.resources)
        api(libs.compose.ui.tooling.preview)
        api(libs.compose.icons.core)
        api(project(":core:common"))
    }
}
