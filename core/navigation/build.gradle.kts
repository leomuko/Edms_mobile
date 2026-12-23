plugins {
    id("edms.kmp.library")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets.commonMain.dependencies {
        api(libs.navigation3.runtime)
        api(libs.savedstate)
        api(libs.kotlinx.serialization.json)
        api(libs.kotlinx.coroutines.core)
    }
}

kotlin {
    sourceSets.getByName("androidHostTest").dependencies {
        // Used only to enumerate sealed subclasses and prove every key is registered for serialization.
        implementation(libs.kotlin.reflect)
    }
}
