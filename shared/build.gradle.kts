plugins {
    id("edms.kmp.compose")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.common)
            implementation(projects.core.designsystem)
            implementation(projects.core.domain)
            implementation(projects.core.navigation)
            implementation(projects.core.platform)
            implementation(projects.core.ui)

            implementation(projects.feature.auth)
            implementation(projects.feature.home)
            implementation(projects.feature.documents)
            implementation(projects.feature.workflows)
            implementation(projects.feature.inbox)
            implementation(projects.feature.tasks)
            implementation(projects.feature.settings)
            implementation(projects.feature.websignin)
            implementation(projects.feature.messages)
            implementation(projects.feature.planner)
            implementation(projects.feature.workspaceTools)

            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.koin.core)
            implementation(libs.koin.compose)
            implementation(libs.koin.compose.viewmodel)
            implementation(libs.lifecycle.viewmodel.compose)
            implementation(libs.lifecycle.runtime.compose)
            implementation(libs.lifecycle.viewmodel.navigation3)
            implementation(libs.navigation3.ui)
            implementation(libs.navigationevent.compose)
            implementation(libs.compose.icons.core)
        }
    }
}
