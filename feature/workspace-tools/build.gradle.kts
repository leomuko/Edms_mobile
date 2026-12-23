plugins { id("edms.kmp.feature") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Intercepts back on the new team and delegation forms to ask about unsaved changes.
            implementation(libs.navigationevent.compose)
        }
    }
}
