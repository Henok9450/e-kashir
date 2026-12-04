plugins {
    id("com.android.application")
}

android {
    namespace = "et.rideledger.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "et.rideledger.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
    }

    signingConfigs {
        create("release") {
            storeFile = file("../rideledger-release.keystore")
            storePassword = "rideledger2026"
            keyAlias = "rideledger"
            keyPassword = "rideledger2026"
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
