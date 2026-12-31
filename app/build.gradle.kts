plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.qxqye.calendarwidget"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.qxqye.calendarwidget"
        minSdk = 26
        targetSdk = 36
        versionCode = 12
        versionName = "1.11"
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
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
