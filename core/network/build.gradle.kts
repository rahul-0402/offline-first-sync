// Pure JVM: the Ktor client and its fake engine don't need Android, so the network layer tests run on the JVM.
plugins {
    alias(libs.plugins.convention.jvm.library)
    alias(libs.plugins.kotlin.serialization)
}

dependencies {
    api(libs.ktor.client.core)
    api(libs.kotlinx.serialization.json)
    api(libs.kotlinx.coroutines.core)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)
    // The fake server is the app's only backend for now, so it ships in main rather than test fixtures.
    implementation(libs.ktor.client.mock)
}
