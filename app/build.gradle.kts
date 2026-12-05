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
 * DroidPy bundles explicit Traditional Chinese fonts so rendering does not
 * depend on the handset's vendor-specific system font fallback.
 * Sources: notofonts/noto-cjk (SIL Open Font License 1.1).
 */
val downloadDroidPyTypographyFonts by tasks.registering {
    val fontDir = layout.projectDirectory.dir("src/main/res/font").asFile
    val licenseFile = layout.projectDirectory.file("src/main/assets/licenses/Noto-CJK-OFL.txt").asFile
    val uiFont = fontDir.resolve("droidpy_noto_sans_tc_regular.otf")
    val codeFont = fontDir.resolve("droidpy_noto_sans_mono_cjk_tc_regular.otf")
    outputs.files(uiFont, codeFont, licenseFile)
    doLast {
        fun fetch(url: String, target: File, minimumBytes: Long) {
            if (target.isFile && target.length() >= minimumBytes) return
            target.parentFile.mkdirs()
            val temporary = File(target.parentFile, target.name + ".download")
            URL(url).openStream().use { input ->
                temporary.outputStream().use { output -> input.copyTo(output) }
            }
            check(temporary.length() >= minimumBytes) {
                "Downloaded font is incomplete: ${target.name} (${temporary.length()} bytes)"
            }
            check(temporary.renameTo(target)) { "Unable to install font resource: ${target.name}" }
        }
        fetch(
            "https://raw.githubusercontent.com/notofonts/noto-cjk/main/Sans/SubsetOTF/TC/NotoSansTC-Regular.otf",
            uiFont,
            1_000_000L
        )
        fetch(
            "https://raw.githubusercontent.com/notofonts/noto-cjk/main/Sans/Mono/NotoSansMonoCJKtc-Regular.otf",
            codeFont,
            10_000_000L
        )
        fetch(
            "https://raw.githubusercontent.com/notofonts/noto-cjk/main/Sans/LICENSE",
            licenseFile,
            1_000L
        )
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
