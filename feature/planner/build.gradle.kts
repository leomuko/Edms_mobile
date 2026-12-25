plugins { id("edms.kmp.feature") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Intercepts back on the event form to ask about unsaved changes.
            implementation(libs.navigationevent.compose)
        }
    }
}
