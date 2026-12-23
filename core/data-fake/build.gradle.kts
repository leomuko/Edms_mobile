plugins { id("edms.kmp.library") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.common)
            implementation(projects.core.domain)
            implementation(projects.core.platform)
            // DemoController and FakeConfig expose coroutine and datetime types.
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
            implementation(libs.koin.core)
        }
        commonTest.dependencies { implementation(libs.turbine) }
    }
}
