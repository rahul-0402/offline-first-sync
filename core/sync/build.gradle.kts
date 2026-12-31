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
    // SyncWorker and SyncScheduler expose WorkManager types.
    api(libs.androidx.work.runtime)

    testImplementation(libs.room.runtime)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.junit4)
    testImplementation(libs.androidx.work.testing)
    testRuntimeOnly(libs.junit.vintage.engine)
}
