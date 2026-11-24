plugins {
    alias(libs.plugins.android.library)

}

android {
    namespace = "com.willone.willdesign.core.config"
    compileSdk { version = release(37) }
    defaultConfig {
        minSdk = 26
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { buildConfig = true }
    defaultConfig {
        // Base URL that serves catalog.json (model URLs inside the catalog are absolute).
        // Default: latest GitHub release of the public content repo. For the local dev server use
        // `./gradlew installDebug -PcontentBaseUrl=http://127.0.0.1:8787/` together with `adb reverse tcp:8787 tcp:8787`.
        val contentBaseUrl = (project.findProperty("contentBaseUrl") as String?)
            ?: "https://github.com/wildanarkan/will-design-content/releases/latest/download/"
        buildConfigField("String", "CONTENT_BASE_URL", "\"$contentBaseUrl\"")
        buildConfigField("long", "MODEL_CACHE_LIMIT_BYTES", "1_073_741_824L")
    }
}

dependencies {
    implementation("javax.inject:javax.inject:1")
}
