plugins {
    id("com.android.application")
}

android {
    namespace = "et.e-Kashir.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "et.e-Kashir.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
    }

    signingConfigs {
        create("release") {
            storeFile = file("../e-Kashir-release.keystore")
            storePassword = "e-Kashir2026"
            keyAlias = "e-Kashir"
            keyPassword = "e-Kashir2026"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
