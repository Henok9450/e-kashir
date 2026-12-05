plugins {
    id("com.android.application")
}

android {
    namespace = "et.e-Cashier.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "et.e-Cashier.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
    }

    signingConfigs {
        create("release") {
            storeFile = file("../e-Cashier-release.keystore")
            storePassword = "e-Cashier2026"
            keyAlias = "e-Cashier"
            keyPassword = "e-Cashier2026"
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
