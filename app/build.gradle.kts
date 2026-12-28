plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Khi build từ tag v4.1.0, phiên bản lấy đúng theo tag để trình cập nhật trong ứng dụng so sánh được.
val baseVersion = System.getenv("GITHUB_REF_NAME")?.takeIf { it.matches(Regex("v\\d+(\\.\\d+){1,2}")) }?.removePrefix("v") ?: "4.0.0"
val ciRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 0
val computedVersionCode = 40000 + ciRunNumber
val computedVersionName = if (ciRunNumber > 0) "$baseVersion.$ciRunNumber" else baseVersion

/** Nhúng APK mẫu của gói icon cá nhân vào assets. */
abstract class EmbedPackTemplate : DefaultTask() {
    @get:InputFiles abstract val apks: ConfigurableFileCollection
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        val apk = apks.asFileTree.files.single { it.extension == "apk" }
        val dir = outputDir.get().asFile
        dir.deleteRecursively()
        dir.mkdirs()
        apk.copyTo(File(dir, "packtemplate.apk"), overwrite = true)
    }
}

android {
    namespace = "com.example.coloros17icon"
    compileSdk = 35

    defaultConfig {
        // Giữ nguyên mã ứng dụng và khoá ký để cài đè lên bản 3.x không mất dữ liệu.
        applicationId = "com.example.coloros17icon.obsidian"
        minSdk = 26
        targetSdk = 35
        versionCode = computedVersionCode
        versionName = computedVersionName
    }

    buildFeatures {
        viewBinding = true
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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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

    packaging {
        resources.excludes += setOf("META-INF/*.kotlin_module", "META-INF/LICENSE*", "META-INF/NOTICE*")
    }
}

val embedPackTemplate = tasks.register<EmbedPackTemplate>("embedPackTemplate") {
    dependsOn(":packtemplate:assembleRelease")
    apks.from(rootProject.layout.projectDirectory.dir("packtemplate/build/outputs/apk/release"))
}

androidComponents {
    onVariants { variant ->
        variant.sources.assets?.addGeneratedSourceDirectory(embedPackTemplate, EmbedPackTemplate::outputDir)
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("com.google.android.material:material:1.12.0")
    implementation("com.android.tools.build:apksig:8.5.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
