plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.optimez.riff"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.optimez.riff"
        minSdk = 24
        targetSdk = 34
        versionCode = 24
        versionName = "18.0-ROG-EXTREME"
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
