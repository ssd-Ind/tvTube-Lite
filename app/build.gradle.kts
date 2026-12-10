plugins {
    id("com.android.application")
}

android {
    namespace = "com.tvtube.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.tvtube.app"
        minSdk = 22
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        ndk {
            // 32-bit Fire TV Stick optimization
            abiFilters += listOf("armeabi-v7a")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.appcompat:appcompat:1.7.0")
}
