plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.loba.keyboard"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.loba.keyboard"
        // On-device speech recognition arrived in Android 12 (API 31).
        minSdk = 31
        targetSdk = 35
        // Each GitHub build counts up, so Android installs it as an update.
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "0.1.${System.getenv("GITHUB_RUN_NUMBER") ?: "0"}"
    }

    signingConfigs {
        // A fixed key checked in on purpose: every build GitHub makes is
        // signed the same way, so a new version installs over the old one
        // instead of asking to uninstall. It is the standard debug key, not
        // a store key, and must never sign a Play Store release.
        getByName("debug") {
            storeFile = file("debug.keystore")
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
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
}
