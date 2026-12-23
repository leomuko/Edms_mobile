plugins { id("edms.kmp.feature") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Intercepts system back on screens with something to close first (selection, sheets, uploads).
            implementation(libs.navigationevent.compose)
        }
    }
}
