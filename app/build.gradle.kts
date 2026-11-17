plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.willone.willdesign"
    compileSdk { version = release(37) }

    defaultConfig {
        applicationId = "com.willone.willdesign"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Debug keystore so the release APK can be installed for testing; replace for distribution.
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:domain"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:config"))
    implementation(project(":core:network"))
    implementation(project(":core:database"))
    implementation(project(":core:data"))
    implementation(project(":asset"))
    implementation(project(":render"))
    implementation(project(":feature:catalog"))
    implementation(project(":feature:detail"))
    implementation(project(":feature:viewer"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    implementation(libs.kotlinx.serialization.json)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    ksp(libs.androidx.hilt.compiler)

    debugImplementation(libs.leakcanary)
}

// Guard: KSP2 has twice produced empty Hilt output for one feature module, which only shows up at runtime as
// "NoSuchMethodException: <ViewModel>.<init>". Fail the build instead of shipping that APK.
val hiltFeatureModules = listOf("feature/catalog", "feature/detail", "feature/viewer")
listOf("Debug", "Release").forEach { variant ->
    val verify = tasks.register("verifyHiltViewModels$variant") {
        group = "verification"
        description = "Checks that every @HiltViewModel has generated Hilt bindings ($variant)."
        hiltFeatureModules.forEach { dependsOn(":${it.replace('/', ':')}:ksp${variant}Kotlin") }
        val root = rootDir
        doLast {
            hiltFeatureModules.forEach { module ->
                val viewModels = File(root, "$module/src/main/java").walk()
                    .filter { it.isFile && it.extension == "kt" && it.readText().contains("@HiltViewModel") }
                    .map { it.nameWithoutExtension }
                    .toList()
                val generated = File(root, "$module/build/generated/ksp/${variant.lowercase()}").walk().map { it.name }.toSet()
                viewModels.forEach { vm ->
                    if ("${vm}_HiltModules.java" !in generated) {
                        throw GradleException("Hilt code generation missing for $vm in :$module ($variant). Re-run the build.")
                    }
                }
            }
        }
    }
    tasks.matching { it.name == "assemble$variant" }.configureEach { dependsOn(verify) }
}
