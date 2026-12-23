# EDMS+ Mobile

Kotlin Multiplatform app (Compose Multiplatform UI) for EDMS+, a document management, approvals and internal communications system. Phase 1 builds every screen on dummy data, Android first. iOS code keeps compiling; the Xcode project comes later.

## Prerequisites

- macOS with JDK 17 (the scripts select it; the machine default may be older), Android SDK with platform 37 and build-tools 36+, an AVD named `Pixel_10`.
- Xcode only for the iOS targets (Kotlin/Native downloads its toolchain on first use).
- Gradle itself is the wrapper (9.6.0). Always run it through `scripts/gw`.

## Run

    scripts/run-demo            # start emulator if needed, build demoDebug, install, launch
    scripts/shot home           # build/shots/home.png (about 540 px wide)
    scripts/ui dump             # what is on screen, one line per element
    scripts/ui tap "Documents"  # also: tap-xy, type, back, swipe-up, swipe-down, swipe-left

Checks:

    scripts/gw :shared:compileAndroidMain
    scripts/gw :shared:testAndroidHostTest
    scripts/gw :shared:compileKotlinIosSimulatorArm64
    scripts/gw :androidApp:assembleDemoDebug :androidApp:assembleDemoRelease

`scripts/gw` queues builds, so parallel calls do not collide.

## Modules

| Module | Role |
|---|---|
| `androidApp` | Application, MainActivity, manifest, icon, splash. Flavor `demo` (suffix `.demo`) |
| `shared` | `App()`, signed-in and signed-out graphs, bottom bar, Koin start, iOS `MainViewController` |
| `core:common` | `DataResult`, `DataError`, `LoadState`, dispatchers, relative date formatting |
| `core:navigation` | `NavKey`s for every screen, `Tab`, `AppNavigator` |
| `core:domain` | Models and repository interfaces |
| `core:data-fake` | In-memory repositories and seed data (demo flavor only) |
| `core:designsystem` | Theme, tokens, components |
| `core:platform` | Biometrics, file picker, scanner and other platform services |
| `feature:*` | auth, home, documents, workflows, inbox, tasks, settings, websignin, messages, planner, workspace-tools, demo |
| `build-logic` | Convention plugins `edms.kmp.library`, `edms.kmp.compose`, `edms.kmp.feature` |

Module build files are a line or two; the conventions live in `build-logic/convention`. Versions are in `gradle/libs.versions.toml`.

## Docs

- [docs/architecture.md](docs/architecture.md): modules, navigation, errors, dummy data, domain contract
- [docs/screens](docs/screens): per-area screen specs
- [docs/test-guide.md](docs/test-guide.md): how to test the demo build, area by area
