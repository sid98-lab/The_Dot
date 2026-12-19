plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.sibisiddharth.thedot"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.sibisiddharth.thedot"
        minSdk = 26
        targetSdk = 36
        versionCode = 16
        versionName = "1.6"
    }

    buildTypes {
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
