plugins { id("edms.kmp.feature") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The demo controls drive the fake data layer directly. Only the demo flavor links this module.
            implementation(projects.core.dataFake)
            implementation(libs.navigationevent.compose)
        }
    }
}
