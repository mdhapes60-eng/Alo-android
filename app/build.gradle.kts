plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
  namespace = "com.alo.app"
  compileSdk = 34
  defaultConfig { applicationId = "com.alo.app"; minSdk = 24; targetSdk = 34; versionCode = 8; versionName = "8.0.0" }
  compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
  kotlinOptions { jvmTarget = "17" }
  buildTypes {
    getByName("release") {
      isMinifyEnabled = false
      // Use Gradle's automatically managed debug certificate for private testing builds.
      // No manually configured keystore or GitHub signing secrets are required.
      signingConfig = signingConfigs.getByName("debug")
    }
  }
}
dependencies {
  implementation("com.squareup.okhttp3:okhttp:4.12.0")
  implementation("androidx.media3:media3-transformer:1.4.1")
  implementation("androidx.media3:media3-effect:1.4.1")
  testImplementation("junit:junit:4.13.2")
}
