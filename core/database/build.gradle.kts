plugins {
    alias(libs.plugins.convention.android.library)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

android {
    namespace = "dev.rahulghag.offlinesync.core.database"
}

room {
    // Checked in, so every schema change shows up in review and migrations can be tested against it.
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    api(projects.core.model)
    api(libs.room.runtime)
    api(libs.kotlinx.coroutines.core)
    ksp(libs.room.compiler)

    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.junit4)
    testRuntimeOnly(libs.junit.vintage.engine)
}
