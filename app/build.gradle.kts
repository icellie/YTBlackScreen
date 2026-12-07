plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.example.ytblackscreen"
    compileSdk = 34

    sourceSets {
        getByName("main") {
            manifest.srcFile("src/main/res/values/app/src/main/AndroidManifest.xml")
            java.srcDirs("src/main/res/values/app/src/main/app/src/main/res/xml/app/src/main/java")
            res.srcDirs("src/main/res/values/app/src/main/app/src/main/res")
        }
    }

    defaultConfig {
        applicationId = "com.example.ytblackscreen"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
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
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
}
