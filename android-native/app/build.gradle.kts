plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.formastudio.poster"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.formastudio.poster"
        minSdk = 24
        targetSdk = 35
        versionCode = 11
        versionName = "3.6.0"

        resourceConfigurations += listOf("en")

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    val releaseKeystoreFile = file(System.getenv("FORMA_KEYSTORE_PATH") ?: "forma-studio.jks")
    signingConfigs {
        if (releaseKeystoreFile.exists()) {
            create("forma") {
                storeFile = releaseKeystoreFile
                storePassword = System.getenv("FORMA_STORE_PASSWORD") ?: "formastudio"
                keyAlias = System.getenv("FORMA_KEY_ALIAS") ?: "formastudio"
                keyPassword = System.getenv("FORMA_KEY_PASSWORD") ?: "formastudio"
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("forma") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isDebuggable = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            excludes += "/META-INF/INDEX.LIST"
            excludes += "/META-INF/DEPENDENCIES"
            excludes += "DebugProbesKt.bin"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("com.caverock:androidsvg-aar:1.4")
}
