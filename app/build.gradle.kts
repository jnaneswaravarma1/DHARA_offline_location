// Merge the relevant parts of this into your new project's app/build.gradle.kts
import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Reads OPENCELLID_API_KEY from local.properties (NEVER committed - see .gitignore)
// so the real key never ends up in this public repo. If the line is missing,
// it falls back to an empty string and RndTestActivity shows "add your key" instead of crashing.
val localProps = Properties()
val localPropsFile = rootProject.file("local.properties")
if (localPropsFile.exists()) {
    localProps.load(FileInputStream(localPropsFile))
}
val openCellIdApiKey: String = localProps.getProperty("OPENCELLID_API_KEY", "")

android {
    namespace = "com.dhara.celltowertest"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.dhara.celltowertest"
        minSdk = 23
        targetSdk = 34
        versionCode = 1
        versionName = "1.0-task1"
        buildConfigField("String", "OPENCELLID_API_KEY", "\"$openCellIdApiKey\"")
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
