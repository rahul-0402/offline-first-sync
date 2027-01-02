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

    testImplementation(testFixtures(projects.core.model))
    testImplementation(libs.room.runtime)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.junit4)
    testImplementation(libs.androidx.work.testing)
    // The tests build the real client on the fake server's engine.
    testImplementation(libs.ktor.client.core)
    testRuntimeOnly(libs.junit.vintage.engine)
}
