plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.pato.irontrack"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pato.irontrack"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "4.3.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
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
    // Minimal dep: NotificationCompat + WindowInsets only.
    implementation("androidx.core:core-ktx:1.15.0")

    // Unit tests only (never packaged into APK).
    testImplementation("junit:junit:4.13.2")
}
