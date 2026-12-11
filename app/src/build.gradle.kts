plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val ciRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
val computedVersionCode = 33000 + ciRunNumber
val computedVersionName = if (ciRunNumber > 0) "3.3.$ciRunNumber" else "3.3.0"

android {
    namespace = "com.example.coloros17icon"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.coloros17icon"
        minSdk = 26
        targetSdk = 35
        versionCode = computedVersionCode
        versionName = computedVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        buildConfig = true
    }

    flavorDimensions += "glassStyle"
    productFlavors {
        // Primary APK: Slate Glass (matches Smoked Slate Keyboard) + Icon Studio + Widgets
        create("obsidian") {
            dimension = "glassStyle"
            applicationIdSuffix = ".obsidian"
            buildConfigField("String", "DEFAULT_PRESET_ID", "\"slate_glass_kb\"")
        }
        // Secondary APK: Pure Icon Pack (NO duplicate app drawer icon, NO duplicate widgets!)
        create("liquidclear") {
            dimension = "glassStyle"
            applicationIdSuffix = ".liquidclear"
            buildConfigField("String", "DEFAULT_PRESET_ID", "\"liquid_clear_v3\"")
        }
    }

    signingConfigs {
        create("release") {
            storeFile = file("coloros17-icon-signing.jks")
            storePassword = System.getenv("KEYSTORE_PASSWORD").takeIf { !it.isNullOrBlank() } ?: "coloros17icon"
            keyAlias = System.getenv("KEY_ALIAS").takeIf { !it.isNullOrBlank() } ?: "coloros17iconkey"
            keyPassword = System.getenv("KEY_PASSWORD").takeIf { !it.isNullOrBlank() } ?: "coloros17icon"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
