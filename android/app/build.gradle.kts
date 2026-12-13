import java.net.URI
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application") version "8.13.2"
    id("org.jetbrains.kotlin.android") version "2.2.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21"
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.21"
}

val apiUrl = providers.gradleProperty("LAUNDRY_API_URL")
    .orElse("http://109.69.63.188")
    .get()
    .trimEnd('/')
val apiUri = URI(apiUrl)
require(
    apiUri.scheme in setOf("http", "https") &&
        apiUri.host != null && apiUri.userInfo == null &&
        apiUri.query == null && apiUri.fragment == null &&
        (apiUri.port == -1 || apiUri.port in 1..65535),
) { "LAUNDRY_API_URL must be an HTTP(S) server address without credentials, query or fragment." }

android {
    namespace = "ru.laundrybooking"
    compileSdk = 36

    defaultConfig {
        applicationId = "ru.laundrybooking"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "0.3.0"
        manifestPlaceholders["inviteHost"] = apiUri.host
        manifestPlaceholders["inviteScheme"] = apiUri.scheme
        buildConfigField("String", "API_URL", "\"$apiUrl\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.10.01"))
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.zxing:core:3.5.4")

    testImplementation("junit:junit:4.13.2")
}
