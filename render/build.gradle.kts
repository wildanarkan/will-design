plugins {
    alias(libs.plugins.android.library)

}

android {
    namespace = "com.willone.willdesign.render"
    compileSdk { version = release(37) }
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

}

dependencies {
    implementation(project(":core:model"))
    api(libs.filament.android)
    api(libs.filament.gltfio)
    api(libs.filament.utils)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.core.ktx)
    testImplementation(libs.junit)
    // org.json is a stub in local unit tests; use the real implementation.
    testImplementation("org.json:json:20250517")
}
