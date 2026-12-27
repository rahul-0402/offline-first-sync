plugins {
    alias(libs.plugins.convention.android.library)
}

android {
    namespace = "dev.rahulghag.offlinesync.core.sync"
}

// Empty until WorkManager arrives, which makes it an Android module. Drop this then.
dependencyAnalysis {
    issues {
        onModuleStructure { severity("ignore") }
    }
}
