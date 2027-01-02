plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.remlive.wallpaper"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.remlive.wallpaper"
        minSdk = 23
        targetSdk = 35
        versionCode = 15
        versionName = "1.4.9"
    }
    // Use the cached CI debug keystore explicitly. Without this explicit path,
    // CI was silently generating a fresh signing identity for every build.
    signingConfigs {
        getByName("debug") {
            storeFile = file("${System.getProperty("user.home")}/.android/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
