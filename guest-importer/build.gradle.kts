plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.hexadecinull.vineos.importer"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.hexadecinull.vineos.importer"
        minSdk = 29
        targetSdk = 33
        versionCode = 1
        versionName = "1.0"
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
}
