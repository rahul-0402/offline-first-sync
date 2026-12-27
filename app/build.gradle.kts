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
    implementation(libs.designsystem)
    implementation(libs.androidx.activity.compose)
}
