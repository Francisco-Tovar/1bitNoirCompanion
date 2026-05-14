plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp) // Required for Room 3.0+
}

android {
    namespace = "com.noir.companion"
    compileSdk = 35 // Downgraded from 36 for stability with current AGP versions

    defaultConfig {
        applicationId = "com.noir.companion"
        minSdk = 31 
        targetSdk = 35 
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true // Essential for high-performance toolmaking
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
            freeCompilerArgs.add("-Xwhen-guards") // Kotlin 2.1+ feature
        }
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    // UI: Jetpack Glance with RemoteCompose backend
    implementation("androidx.glance:glance-appwidget:1.2.0-rc01")
    implementation("androidx.glance:glance-material3:1.2.0-rc01")

    // UI: Standard Compose for MainActivity
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation(platform("androidx.compose:compose-bom:2024.10.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")

    implementation("androidx.room:room-runtime:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")

    // Infrastructure: WorkManager for state aging
    val workVersion = "2.11.2"
    implementation("androidx.work:work-runtime-ktx:$workVersion")

    // Storage: DataStore for UI preferences
    implementation("androidx.datastore:datastore-preferences:1.3.0-alpha09")

    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

