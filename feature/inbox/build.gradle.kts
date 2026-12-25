plugins { id("edms.kmp.feature") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Intercepts back on the new memo form to ask about the draft.
            implementation(libs.navigationevent.compose)
        }
    }
}
