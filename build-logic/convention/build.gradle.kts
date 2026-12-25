plugins {
    `kotlin-dsl`
}

group = "com.edmsplus.mobile.buildlogic"

dependencies {
    compileOnly(libs.android.gradle.plugin)
    compileOnly(libs.kotlin.gradle.plugin)
    compileOnly(libs.compose.gradle.plugin)
    compileOnly(libs.compose.compiler.gradle.plugin)
    compileOnly(libs.kotlin.serialization.gradle.plugin)
}

gradlePlugin {
    plugins {
        register("kmpLibrary") {
            id = "edms.kmp.library"
            implementationClass = "KmpLibraryConventionPlugin"
        }
        register("kmpCompose") {
            id = "edms.kmp.compose"
            implementationClass = "KmpComposeConventionPlugin"
        }
        register("kmpFeature") {
            id = "edms.kmp.feature"
            implementationClass = "KmpFeatureConventionPlugin"
        }
    }
}
