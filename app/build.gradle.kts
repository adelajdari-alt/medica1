plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "ir.medica.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "ir.medica.app"
        minSdk = 23
        targetSdk = 34
        versionCode = 6
        versionName = "1.2.3"
    }

    signingConfigs {
        create("release") {
            val storePath = System.getenv("MEDICA_KEYSTORE_FILE")
            if (!storePath.isNullOrBlank()) {
                storeFile = file(storePath)
                storePassword = System.getenv("MEDICA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("MEDICA_KEY_ALIAS")
                keyPassword = System.getenv("MEDICA_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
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
