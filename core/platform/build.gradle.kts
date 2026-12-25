plugins { id("edms.kmp.compose") }

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.common)
            // Exposed in signatures (ImageBitmap, @Composable rememberXxx).
            api(libs.compose.runtime)
            api(libs.compose.ui)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.lifecycle.runtime.compose)
        }
        commonTest.dependencies { implementation(libs.turbine) }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.fragment)
            implementation(libs.androidx.biometric)
            implementation(libs.gms.mlkit.document.scanner)
            implementation(libs.gms.code.scanner)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.koin.android)
        }
    }
}
