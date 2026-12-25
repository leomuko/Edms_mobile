plugins { id("edms.kmp.library") }

kotlin {
    sourceSets.commonMain.dependencies {
        api(projects.core.common)
        api(libs.kotlinx.coroutines.core)
        api(libs.kotlinx.datetime)
    }
}
