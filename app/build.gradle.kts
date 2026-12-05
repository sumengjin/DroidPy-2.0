import java.io.File
import java.net.URL

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "org.droidpy.next"
    compileSdk = 35

    defaultConfig {
        applicationId = "org.droidpy.next"
        minSdk = 29
        targetSdk = 35
        versionCode = 20000
        versionName = "2.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "channel"

    productFlavors {
        create("stable") {
            dimension = "channel"
            versionCode = 20000
            versionName = "2.0.0"
            buildConfigField("int", "BRIDGE_PORT", "8765")
        }
        create("beta") {
            dimension = "channel"
            applicationIdSuffix = ".beta"
            versionCode = 20003
            versionName = "2.0.0-Beta"
            // Termux executes native binaries from files/usr. Android 10 blocks
            // execve() from an app's writable home directory for targetSdk 29+,
            // so keep Beta at API 28 (matching the working legacy DroidPy project).
            // This also retains legacy shared-storage path access on Android 10–13.
            targetSdk = 28
            buildConfigField("int", "BRIDGE_PORT", "8767")
        }
    }

    signingConfigs {
        create("release") {
            val storeFilePath = System.getenv("DROIDPY_STORE_FILE")
            if (!storeFilePath.isNullOrBlank()) {
                storeFile = file(storeFilePath)
                storePassword = System.getenv("DROIDPY_STORE_PASSWORD")
                keyAlias = System.getenv("DROIDPY_KEY_ALIAS")
                keyPassword = System.getenv("DROIDPY_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}


/*
 * Bundle a distinctive Taiwan Traditional Chinese face, but subset it to the
 * Big5/CP950 repertoire. The subset excludes ASCII so code surfaces can keep
 * Android's native monospace Latin glyphs through Typeface's fallback chain.
 * Source: ButTaiwan/gensen-font (SIL Open Font License 1.1).
 */
val downloadDroidPyTypographyFonts by tasks.registering {
    val fontDir = layout.projectDirectory.dir("src/main/res/font").asFile
    val licenseFile = layout.projectDirectory.file("src/main/assets/licenses/GenSenRounded-OFL.txt").asFile
    val sourceFont = layout.buildDirectory.file("generated/fonts/GenSenRounded2TW-R.otf").get().asFile
    val subsetFont = fontDir.resolve("droidpy_gensen_rounded_tw_cjk.otf")
    outputs.files(subsetFont, licenseFile)
    doLast {
        fun fetch(url: String, target: File, minimumBytes: Long) {
            if (target.isFile && target.length() >= minimumBytes) return
            target.parentFile.mkdirs()
            val temporary = File(target.parentFile, target.name + ".download")
            URL(url).openStream().use { input ->
                temporary.outputStream().use { output -> input.copyTo(output) }
            }
            check(temporary.length() >= minimumBytes) {
                "Downloaded font/license is incomplete: ${target.name} (${temporary.length()} bytes)"
            }
            check(temporary.renameTo(target)) { "Unable to install font resource: ${target.name}" }
        }
        fetch(
            "https://raw.githubusercontent.com/ButTaiwan/gensen-font/master/otf/TW/GenSenRounded2TW-R.otf",
            sourceFont,
            15_000_000L
        )
        fetch(
            "https://raw.githubusercontent.com/ButTaiwan/gensen-font/master/SIL_Open_Font_License_1.1.txt",
            licenseFile,
            1_000L
        )
        if (!subsetFont.isFile || subsetFont.length() < 1_000_000L) {
            subsetFont.parentFile.mkdirs()
            val python = System.getenv("PYTHON") ?: "python3"
            val process = ProcessBuilder(
                python,
                rootProject.file("scripts/subset_traditional_chinese_font.py").absolutePath,
                sourceFont.absolutePath,
                subsetFont.absolutePath
            ).redirectErrorStream(true).start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            check(process.waitFor() == 0) { "Font subsetting failed: $output" }
            logger.lifecycle(output)
        }
        check(subsetFont.isFile && subsetFont.length() >= 1_000_000L) {
            "Traditional Chinese font subset was not generated"
        }
    }
}

tasks.named("preBuild").configure {
    dependsOn(downloadDroidPyTypographyFonts)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation("com.termux.termux-app:terminal-view:0.118.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation("androidx.compose.material:material-icons-extended")

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
