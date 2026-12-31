plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.spotless) apply false
    alias(libs.plugins.dependency.analysis) apply false
    alias(libs.plugins.kover) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
    alias(libs.plugins.convention.spotless)
    alias(libs.plugins.convention.dependency.analysis)
    alias(libs.plugins.convention.coverage)
}

dependencies {
    kover(projects.app)
    kover(projects.core.model)
    kover(projects.core.database)
    kover(projects.core.network)
    kover(projects.core.sync)
    kover(projects.feature.list)
    kover(projects.feature.detail)
}

dependencyAnalysis {
    structure {
        // Room's generated code calls into room-common and sqlite, which only ever arrive with room-runtime.
        bundle("room") {
            includeGroup("androidx.room")
            includeGroup("androidx.sqlite")
        }
        // Ktor ships as many small artifacts (http, utils, serialization) that only arrive through the client ones.
        bundle("ktor") {
            includeGroup("io.ktor")
        }
        // WorkManager's API carries JSpecify nullness annotations; they only ever arrive with work-runtime.
        bundle("work") {
            includeGroup("androidx.work")
            includeDependency("org.jspecify:jspecify")
        }
        bundle("kotlinx-serialization") {
            includeDependency("org.jetbrains.kotlinx:kotlinx-serialization-core")
            includeDependency("org.jetbrains.kotlinx:kotlinx-serialization-json")
        }
    }
}

kover {
    reports {
        filters {
            excludes {
                // Room's generated DAO and database implementations; the DAO tests exercise them anyway.
                classes("*_Impl", "*_Impl\$*")
            }
        }
    }
}
