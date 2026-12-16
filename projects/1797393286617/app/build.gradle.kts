plugins {
    id("com.android.application") version "8.5.2"
    kotlin("android") version "1.9.24"
}

android {
    compileSdk = 34
    namespace = "com.example.quizgame"

    defaultConfig {
        applicationId = "com.example.quizgame"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            // debug specific configuration can be added here
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    // Ensure assets are packaged
    sourceSets["main"].assets.srcDir("src/main/assets")
}

dependencies {
    // AndroidX core utilities
    implementation("androidx.core:core-ktx:1.13.1")
    // Activity KTX provides ComponentActivity
    implementation("androidx.activity:activity-ktx:1.8.2")
    // AppCompat for the theme used in the manifest
    implementation("androidx.appcompat:appcompat:1.7.0")
}
