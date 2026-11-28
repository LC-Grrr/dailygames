plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.dailyhub.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.dailyhub.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "1.1"
    }

    // One fixed key for every build, so a new APK installs as an update
    // over the previous one (random per-build debug keys make Android refuse).
    signingConfigs {
        create("shared") {
            storeFile = file("dailygames.jks")
            storePassword = "dailygames"
            keyAlias = "dailygames"
            keyPassword = "dailygames"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("shared")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("shared")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

// No extra libraries: the app only uses the Android framework's WebView.
