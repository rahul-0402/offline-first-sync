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
