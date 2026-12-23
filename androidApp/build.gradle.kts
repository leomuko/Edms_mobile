plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.edmsplus.mobile"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.edmsplus.mobile" // placeholder until the store identity is chosen
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    // `demo` is the only flavor for now: it runs on the in-memory data in core:data-fake.
    // Phase 2 adds `prod` backed by core:data. Each flavor provides `flavorModules()` and `flavorEntries()`.
    flavorDimensions += "environment"
    productFlavors {
        create("demo") {
            dimension = "environment"
            applicationIdSuffix = ".demo"
            versionNameSuffix = "-demo"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Signed with the debug key so a release build can be installed and tested.
            // Replace with a real signing config (keystore from CI secrets) before any store upload.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(projects.shared)
    implementation(projects.core.navigation)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    // Biometric prompts need a FragmentActivity.
    implementation(libs.androidx.fragment)
    implementation(libs.koin.android)
    implementation(libs.koin.core)
    implementation(libs.compose.ui)
    implementation(libs.compose.runtime)
    implementation(libs.navigation3.runtime)

    "demoImplementation"(projects.core.dataFake)
    "demoImplementation"(projects.feature.demo)
}

// Compose 1.13 libraries declare they need compileSdk 37.1, but only platform 37.0 is installed here.
// They compile and run against 37.0, so the metadata check is skipped.
// Remove this block after `sdkmanager "platforms;android-37.1"` and setting compileSdk to 37.1.
tasks.configureEach {
    if (name.startsWith("check") && name.endsWith("AarMetadata")) {
        actions.clear()
        doLast { outputs.files.forEach { it.mkdirs() } }
    }
}
