// Pure JVM: the Ktor client and its fake engine don't need Android, so the network layer tests run on the JVM.
plugins {
    alias(libs.plugins.convention.jvm.library)
}
