// Convention plugins, the version catalog and the design system all come from JitPack, pinned in gradle.properties.
pluginManagement {
    val buildLogic = providers.gradleProperty("buildLogic.version").get()
    repositories {
        maven("https://jitpack.io") {
            content { includeGroup("com.github.rahul-0402.android-build-logic") }
        }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id.startsWith("convention.")) {
                useModule("com.github.rahul-0402.android-build-logic:convention:$buildLogic")
            }
        }
    }
}

dependencyResolutionManagement {
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        maven("https://jitpack.io") {
            content {
                includeGroup("com.github.rahul-0402.android-build-logic")
                includeModule("com.github.rahul-0402", "compose-design-system")
            }
        }
        google()
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(
                "com.github.rahul-0402.android-build-logic:catalog:${providers.gradleProperty(
                    "buildLogic.version",
                ).get()}",
            )
            // App-specific, so it lives here rather than in the shared catalog.
            library(
                "designsystem",
                "com.github.rahul-0402",
                "compose-design-system",
            ).version(providers.gradleProperty("designSystem.version").get())

            // Belong in the shared catalog next to the other lifecycle artifacts; here until build-logic's next release.
            library("androidx-lifecycle-runtime-compose", "androidx.lifecycle", "lifecycle-runtime-compose")
                .versionRef("lifecycle")
            library("androidx-lifecycle-process", "androidx.lifecycle", "lifecycle-process").versionRef("lifecycle")

            // Only this repo persists anything so far. They move to the shared catalog when a second one does.
            version("room", "2.8.5")
            library("room-runtime", "androidx.room", "room-runtime").versionRef("room")
            library("room-compiler", "androidx.room", "room-compiler").versionRef("room")
            library("room-testing", "androidx.room", "room-testing").versionRef("room")
            plugin("room", "androidx.room").versionRef("room")
            plugin("ksp", "com.google.devtools.ksp").version("2.3.16")

            // Only :core:network talks HTTP. Same rule as Room: shared catalog once a second repo needs them.
            version("ktor", "3.6.3")
            library("ktor-client-core", "io.ktor", "ktor-client-core").versionRef("ktor")
            library("ktor-client-mock", "io.ktor", "ktor-client-mock").versionRef("ktor")
            library("ktor-client-content-negotiation", "io.ktor", "ktor-client-content-negotiation").versionRef("ktor")
            library("ktor-serialization-kotlinx-json", "io.ktor", "ktor-serialization-kotlinx-json").versionRef("ktor")
            library("kotlinx-serialization-json", "org.jetbrains.kotlinx", "kotlinx-serialization-json")
                .version("1.13.0")
            plugin("kotlin-serialization", "org.jetbrains.kotlin.plugin.serialization").versionRef("kotlin")

            // Same rule again: only this repo schedules background work.
            version("work", "2.12.0")
            library("androidx-work-runtime", "androidx.work", "work-runtime").versionRef("work")
            library("androidx-work-testing", "androidx.work", "work-testing").versionRef("work")

            // Room needs a real SQLite under unit tests; Robolectric is JUnit 4, so it runs on the vintage engine.
            library("robolectric", "org.robolectric", "robolectric").version("4.18.1")
            library("androidx-test-core", "androidx.test", "core").version("1.7.0")
            library("androidx-test-monitor", "androidx.test", "monitor").version("1.8.0")
            library("junit4", "junit", "junit").version("4.13.2")
            library("junit-vintage-engine", "org.junit.vintage", "junit-vintage-engine").withoutVersion()
        }
    }
}

rootProject.name = "offline-first-sync"
include(":app")
include(":core:model")
include(":core:database")
include(":core:network")
include(":core:sync")
include(":feature:list")
include(":feature:detail")

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")
