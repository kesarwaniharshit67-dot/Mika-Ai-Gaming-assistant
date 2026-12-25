plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.mika.ai.os"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.mika.ai.os"
        minSdk = 26
        targetSdk = 35
        versionCode = 4
        versionName = "3.1.0-vroid-cockpit-voice"
        vectorDrawables.useSupportLibrary = true
    }

    val persistentDebugKeystore = file("debug.keystore")
    if (persistentDebugKeystore.exists()) {
        signingConfigs {
            getByName("debug") {
                storeFile = persistentDebugKeystore
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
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
    }
    androidResources {
        noCompress += listOf("glb", "vrm", "ktx", "filamat")
    }
}

dependencies {
    implementation(project(":core:mika"))
    implementation(project(":core:ai-providers"))
    implementation(project(":core:memory"))
    implementation(project(":core:voice"))
    implementation(project(":core:character-3d"))
    implementation(project(":core:device-profiler"))
    implementation(project(":core:security"))
    implementation(project(":core:automation"))
    implementation(project(":core:ui-pcb"))
    implementation(project(":feature:gaming-overlay"))
    implementation(project(":feature:game-analysis"))
    implementation(project(":feature:music"))
    implementation(project(":feature:ecosystem"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.icons)

    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
}
