plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.sidlab.thedot"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.sidlab.thedot"
        minSdk = 26
        targetSdk = 36
        versionCode = 6
        versionName = "1.0.2"
    }

    buildTypes {
        // The Google Pay test: installs beside The Dot from Google Play, as "The Dot Test".
        debug {
            applicationIdSuffix = ".paytest"
            versionNameSuffix = "-paytest"
        }
        release {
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

// No extra libraries: the app uses only plain Android, so there is less to go wrong.
dependencies {
}
