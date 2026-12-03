plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

val localAppData: String? = System.getenv("LOCALAPPDATA")
if (!localAppData.isNullOrBlank()) {
    allprojects {
        layout.buildDirectory.set(file("$localAppData/ControlCarnesBuild/${project.name}"))
    }
}
