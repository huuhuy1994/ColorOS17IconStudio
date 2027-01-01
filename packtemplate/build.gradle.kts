import java.util.Base64

plugins {
    id("com.android.application")
}

/** Tạo các ô ảnh trống và chép lớp nền, lịch 31 ngày từ ứng dụng chính. Trình tạo gói sẽ thay nội dung từng ô. */
abstract class PackSlots : DefaultTask() {
    @get:Input abstract val count: Property<Int>
    @get:InputFiles abstract val shared: ConfigurableFileCollection
    @get:OutputDirectory abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        val dir = outputDir.get().dir("drawable-nodpi").asFile
        dir.deleteRecursively()
        dir.mkdirs()
        val pixel = Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==")
        for (i in 0 until count.get()) File(dir, "s%03d.png".format(i)).writeBytes(pixel)
        shared.files.forEach { it.copyTo(File(dir, it.name), overwrite = true) }
    }
}

android {
    namespace = "com.example.coloros17icon.pack"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.example.coloros17icon.pack"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release { isMinifyEnabled = false }
    }

    androidResources {
        noCompress += listOf("png", "webp")
    }

    lint { checkReleaseBuilds = false }
}

val art = rootProject.file("app/src/main/res/drawable-nodpi")
val slots = tasks.register<PackSlots>("packSlots") {
    count.set(500)
    shared.from(fileTree(art) { include("ic_calendar_*.webp", "iconback.webp", "iconmask.webp", "iconupon.webp", "ic_launcher_fg.webp") })
}

androidComponents {
    onVariants { variant ->
        variant.sources.res?.addGeneratedSourceDirectory(slots, PackSlots::outputDir)
    }
}
