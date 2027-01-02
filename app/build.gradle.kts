plugins {
    alias(libs.plugins.convention.android.application)
    alias(libs.plugins.convention.android.compose)
}

android {
    namespace = "dev.rahulghag.offlinesync"

    defaultConfig {
        applicationId = "dev.rahulghag.offlinesync"
        versionCode = 1
        versionName = "0.1"
    }
}

dependencies {
    implementation(projects.core.model)
    implementation(projects.core.database)
    implementation(projects.core.sync)
    implementation(projects.core.network)
    implementation(projects.feature.list)
    implementation(projects.feature.detail)
    implementation(libs.designsystem)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.lifecycle.process)
    // The sync engine's client is built here, on the fake server's engine.
    implementation(libs.ktor.client.core)

    testImplementation(testFixtures(projects.core.model))
}
