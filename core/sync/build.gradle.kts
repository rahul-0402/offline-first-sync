plugins {
    alias(libs.plugins.convention.android.library)
}

android {
    namespace = "dev.rahulghag.offlinesync.core.sync"
}

dependencies {
    api(projects.core.model)
    // The repository's constructor takes the DAO, so the database module is part of this module's API.
    api(projects.core.database)
    api(projects.core.network)
    api(libs.kotlinx.coroutines.core)

    testImplementation(libs.room.runtime)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage.engine)
}

// No Android APIs until WorkManager arrives, which makes it an Android module for real. Drop this then.
dependencyAnalysis {
    issues {
        onModuleStructure { severity("ignore") }
    }
}
