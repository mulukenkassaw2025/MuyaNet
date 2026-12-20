import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    id("com.google.gms.google-services")
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun localConfigProperty(name: String): String = (
    localProperties.getProperty(name)
        ?: project.findProperty(name) as? String
        ?: System.getenv(name)
        ?: ""
    ).trim()
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")

val cloudinaryCloudName = localConfigProperty("CLOUDINARY_CLOUD_NAME")
val cloudinaryProfileUploadPreset = localConfigProperty("CLOUDINARY_PROFILE_UPLOAD_PRESET")
val cloudinaryPortfolioUploadPreset = localConfigProperty("CLOUDINARY_PORTFOLIO_UPLOAD_PRESET")
val cloudinaryVerificationUploadPreset = localConfigProperty("CLOUDINARY_VERIFICATION_UPLOAD_PRESET")

android {
    namespace = "com.muyanet.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.muyanet.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "CLOUDINARY_CLOUD_NAME", "\"$cloudinaryCloudName\"")
        buildConfigField(
            "String",
            "CLOUDINARY_PROFILE_UPLOAD_PRESET",
            "\"$cloudinaryProfileUploadPreset\""
        )
        buildConfigField(
            "String",
            "CLOUDINARY_PORTFOLIO_UPLOAD_PRESET",
            "\"$cloudinaryPortfolioUploadPreset\""
        )
        buildConfigField(
            "String",
            "CLOUDINARY_VERIFICATION_UPLOAD_PRESET",
            "\"$cloudinaryVerificationUploadPreset\""
        )
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.androidx.navigation.compose)
    testImplementation(libs.junit)
    testImplementation("org.json:json:20260814")
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Firebase BoM
    implementation(platform("com.google.firebase:firebase-bom:35.2.0"))

    // Firebase Authentication
    implementation("com.google.firebase:firebase-auth")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")

    // Cloud Firestore
    implementation("com.google.firebase:firebase-firestore")
    implementation("com.google.firebase:firebase-functions")
}
