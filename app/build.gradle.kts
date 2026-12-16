plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
  namespace = "com.alo.app"
  compileSdk = 34
  defaultConfig { applicationId = "com.alo.app"; minSdk = 24; targetSdk = 34; versionCode = 8; versionName = "8.0.0" }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  kotlinOptions { jvmTarget = "17" }
  val releaseKeystorePath = System.getenv("ALO_KEYSTORE_PATH")
  if (!releaseKeystorePath.isNullOrBlank()) {
    signingConfigs {
      create("release") {
        storeFile = file(releaseKeystorePath)
        storePassword = System.getenv("ALO_KEYSTORE_PASSWORD")
        keyAlias = System.getenv("ALO_KEY_ALIAS")
        keyPassword = System.getenv("ALO_KEY_PASSWORD")
      }
    }
  }
  buildTypes {
    getByName("release") {
      isMinifyEnabled = false
      if (!releaseKeystorePath.isNullOrBlank()) {
        signingConfig = signingConfigs.getByName("release")
      }
    }
  }
}
dependencies {
  implementation("com.squareup.okhttp3:okhttp:4.12.0")
  testImplementation("junit:junit:4.13.2")
}
