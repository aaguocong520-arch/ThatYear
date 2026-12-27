plugins {
    id("com.android.application")
    kotlin("android")
}

android {
    namespace = "app.redmemory"
    compileSdk = 34

    defaultConfig {
        applicationId = "app.redmemory"
        minSdk = 24
        targetSdk = 34
        versionCode = 142
        versionName = "3.8.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
