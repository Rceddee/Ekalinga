plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.google.services)
}

import java.util.Properties

val localProperties = Properties().apply {
    val localFile = rootProject.file("local.properties")
    if (localFile.exists()) {
        localFile.inputStream().use { load(it) }
    }
}
val resolvedGeminiProxyUrl: String = localProperties.getProperty("GEMINI_PROXY_URL")
    ?.takeIf { it.isNotBlank() }
    ?: providers.gradleProperty("GEMINI_PROXY_URL").orNull.orEmpty()
val resolvedCloudinaryName: String = localProperties.getProperty("CLOUDINARY_CLOUD_NAME") ?: ""
val resolvedCloudinaryPreset: String = localProperties.getProperty("CLOUDINARY_UPLOAD_PRESET") ?: ""

// Signing config — read from local.properties (not committed to VCS)
val resolvedKeyStorePath: String = localProperties.getProperty("KEY_STORE_PATH") ?: ""
val resolvedKeyStorePassword: String = localProperties.getProperty("KEY_STORE_PASSWORD") ?: ""
val resolvedKeyAlias: String = localProperties.getProperty("KEY_ALIAS") ?: ""
val resolvedKeyPassword: String = localProperties.getProperty("KEY_PASSWORD") ?: ""

android {
    namespace = "com.capstone.ekalinga"
    compileSdk = 35

    signingConfigs {
        create("release") {
            if (resolvedKeyStorePath.isNotBlank()) {
                storeFile = rootProject.file(resolvedKeyStorePath)
                storePassword = resolvedKeyStorePassword
                keyAlias = resolvedKeyAlias
                keyPassword = resolvedKeyPassword
            }
        }
    }

    defaultConfig {
        applicationId = "com.capstone.ekalinga"
        minSdk = 26
        targetSdk = 35
        versionCode = 6
        versionName = "1.4.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "GEMINI_PROXY_URL", "\"$resolvedGeminiProxyUrl\"")
        buildConfigField("String", "CLOUDINARY_CLOUD_NAME", "\"$resolvedCloudinaryName\"")
        buildConfigField("String", "CLOUDINARY_UPLOAD_PRESET", "\"$resolvedCloudinaryPreset\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (resolvedKeyStorePath.isNotBlank()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    // Core Android / Lifecycle
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    // Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    // Material Components (XML Themes)
    implementation(libs.material)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)
    ksp(libs.androidx.room.compiler)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)

    // Firebase
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth.ktx)
    implementation(libs.firebase.firestore.ktx)
    implementation(libs.cloudinary.android)
    implementation(libs.firebase.messaging.ktx)
    implementation(libs.firebase.analytics.ktx)

    // Play Services Auth
    implementation(libs.play.services.auth)

    // Coil
    implementation(libs.coil.compose)

    // Accompanist
    implementation(libs.accompanist.systemuicontroller)

    // Location & SOS
    implementation(libs.play.services.location)
    implementation(libs.osmdroid.android)

    // Google ML Kit OCR
    implementation(libs.play.services.mlkit.text.recognition)

    // CameraX
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp("androidx.hilt:hilt-compiler:1.2.0")

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.mockk)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.turbine)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
