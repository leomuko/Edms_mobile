rootProject.name = "edms-mobile"

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":androidApp")
include(":shared")

include(":core:common")
include(":core:domain")
include(":core:data-fake")
include(":core:designsystem")
include(":core:navigation")
include(":core:platform")
include(":core:ui")

include(":feature:auth")
include(":feature:home")
include(":feature:documents")
include(":feature:workflows")
include(":feature:inbox")
include(":feature:tasks")
include(":feature:settings")
include(":feature:websignin")
include(":feature:messages")
include(":feature:planner")
include(":feature:workspace-tools")
include(":feature:demo")
