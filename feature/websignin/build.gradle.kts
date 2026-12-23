plugins { id("edms.kmp.feature") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Intercepts back on the backup codes step to ask before leaving.
            implementation(libs.navigationevent.compose)
        }
    }
}
