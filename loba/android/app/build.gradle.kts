plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.loba.keyboard"
    compileSdk = 36

    defaultConfig {
        applicationId = "app.loba.keyboard"
        // On-device speech recognition arrived in Android 12 (API 31).
        minSdk = 31
        // Google Play requires the newest Android version as the target.
        targetSdk = 36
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
        // The Play Store upload key. Never in the repo: CI writes it from the
        // LOBA_UPLOAD_KEYSTORE secret and points this variable at the file.
        val upload = System.getenv("LOBA_UPLOAD_KEYSTORE_FILE")
        if (upload != null) {
            create("upload") {
                storeFile = file(upload)
                storeType = "pkcs12"
                storePassword = System.getenv("LOBA_UPLOAD_PASSWORD")
                keyAlias = "loba-upload"
                keyPassword = System.getenv("LOBA_UPLOAD_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("debug")
        }
        // What goes to Google Play: not debuggable (so the sponsor's free
        // first week applies), signed with the upload key.
        getByName("release") {
            signingConfig = signingConfigs.findByName("upload")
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
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
}
