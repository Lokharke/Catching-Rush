import java.util.Properties
import java.io.FileInputStream

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

fun loadProps(fileName: String): Properties =
    Properties().apply {
        val file = rootProject.file(fileName)
        if (file.exists()) load(FileInputStream(file))
    }


android {
    namespace = "com.catchingrush"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.catchingrush"
        minSdk = 24
        targetSdk = 36
        versionCode = 5
        versionName = "1.0.0"
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    buildTypes {
        debug {
            val props = loadProps("debug.properties")
            buildConfigField("String", "ADMOB_REWARDED_ID", "\"${props.getProperty("admob.rewarded.id") ?: ""}\"")
            buildConfigField("String", "ADMOB_BANNER_ID", "\"${props.getProperty("admob.banner.id") ?: ""}\"")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val props = loadProps("release.properties")
            buildConfigField("String", "ADMOB_REWARDED_ID", "\"${props.getProperty("admob.rewarded.id") ?: ""}\"")
            buildConfigField("String", "ADMOB_BANNER_ID", "\"${props.getProperty("admob.banner.id") ?: ""}\"")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlin {
        target {
            compilerOptions {
                optIn.add("kotlin.RequiresOptIn")
            }
        }
    }
}

dependencies {
    implementation("androidx.activity:activity-ktx:1.13.0")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.appcompat:appcompat:1.8.0")
    implementation("androidx.viewpager2:viewpager2:1.1.0")
    implementation("com.google.android.material:material:1.14.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.2")
    implementation("com.google.android.gms:play-services-ads:25.5.0")

}
