plugins {
    alias(libs.plugins.convention.jvm.library)
    `java-test-fixtures`
}

dependencies {
    api(libs.kotlinx.coroutines.core)
}
