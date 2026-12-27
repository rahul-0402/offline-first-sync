plugins {
    alias(libs.plugins.convention.android.library)
}

android {
    namespace = "dev.rahulghag.offlinesync.core.database"
}

// Empty until Room arrives, which makes it an Android module. Drop this then.
dependencyAnalysis {
    issues {
        onModuleStructure { severity("ignore") }
    }
}
