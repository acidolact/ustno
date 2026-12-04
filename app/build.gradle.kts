import com.android.build.api.variant.ApplicationVariant
import java.net.URI
import java.security.MessageDigest

plugins {
    id("com.android.application")
    kotlin("plugin.serialization") version "2.4.0"
    kotlin("plugin.compose") version "2.4.0"
}

/** Puts the file at [url] into [outputFile] and accepts it only if its SHA-256 is [sha256]. */
abstract class DownloadVerifiedFile : DefaultTask() {
    @get:Input
    abstract val url: Property<String>

    @get:Input
    abstract val sha256: Property<String>

    @get:OutputFile
    abstract val outputFile: RegularFileProperty

    @TaskAction
    fun download() {
        val target = outputFile.get().asFile
        if (target.isFile && hash(target) == sha256.get()) return
        target.delete()
        target.parentFile.mkdirs()
        val part = File(target.parentFile, target.name + ".part")
        val connection = URI(url.get()).toURL().openConnection()
        connection.connectTimeout = 30_000
        connection.readTimeout = 60_000
        connection.getInputStream().use { input ->
            part.outputStream().use { output -> input.copyTo(output) }
        }
        val actual = hash(part)
        if (actual != sha256.get()) {
            part.delete()
            throw GradleException("SHA-256 mismatch for ${url.get()}: expected ${sha256.get()}, got $actual")
        }
        if (!part.renameTo(target)) throw GradleException("Cannot save ${target.path}")
    }

    private fun hash(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

/** Copies [modelFiles] into the [subdir] folder of [outputDir], which becomes an assets folder of a variant. */
abstract class CollectModelAssets : DefaultTask() {
    @get:Input
    abstract val subdir: Property<String>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val modelFiles: ConfigurableFileCollection

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun collect() {
        val target = File(outputDir.get().asFile, subdir.get())
        modelFiles.forEach { it.copyTo(File(target, it.name), overwrite = true) }
    }
}

// sherpa-onnx (speech recognition) is neither on Maven nor kept in git: the AAR comes from the official release.
val downloadSherpaOnnx = tasks.register<DownloadVerifiedFile>("downloadSherpaOnnx") {
    url.set("https://github.com/k2-fsa/sherpa-onnx/releases/download/v1.13.8/sherpa-onnx-1.13.8.aar")
    sha256.set("633c24321e06b1fe79feafa03ea16cbc0f8a286641e2da3559bac91bdb13bd96")
    outputFile.set(layout.buildDirectory.file("sherpa-onnx/sherpa-onnx-1.13.8.aar"))
}

// The speech model is not kept in git either: its files are downloaded from a pinned revision, verified and put
// into the assets of the APK. Names and hashes repeat dev.ustno.keyboard.asr.ModelCatalog (see ModelCatalogTest).
val modelSource = "https://huggingface.co/csukuangfj/sherpa-onnx-nemo-transducer-punct-giga-am-v4-ru-en-2026-11-28"
val modelRevision = "963201ca6ea635f0c37efa8b1d1ab62f9b47cdb1"
val modelDownloads = mapOf(
    "encoder.int8.onnx" to "fb46dc31e87e4984dae9a2505dceb2cb9bf7b45dc12992dd09425dc0a773ce9d",
    "decoder.onnx" to "af4b2b18119edd8886f7f1707e425fdf6d33b04fecee10694946c097b75073d2",
    "joiner.onnx" to "5dd00da87105cefba92ee239a04d6e1fdb8b22c3e8240223aa435da732828aee",
).map { (fileName, hash) ->
    val taskName = "downloadModel" + fileName.substringBefore('.').replaceFirstChar { it.uppercase() }
    tasks.register<DownloadVerifiedFile>(taskName) {
        url.set("$modelSource/resolve/$modelRevision/$fileName")
        sha256.set(hash)
        outputFile.set(layout.buildDirectory.file("gigaam-v4/$fileName"))
    }
}

// The text recognition models (PP-OCR, ONNX, Apache-2.0) come the same way, from a pinned revision; the file names
// are those of the assets and repeat dev.ustno.keyboard.scan.ocr.OcrModelCatalog (see OcrModelCatalogTest).
val ocrSource = "https://huggingface.co/monkt/paddleocr-onnx"
val ocrRevision = "7b02d0a30a07ba2b92ad1ff5a8941ae2c633de65"

fun registerOcrDownload(taskName: String, remotePath: String, fileName: String, hash: String) =
    tasks.register<DownloadVerifiedFile>(taskName) {
        url.set("$ocrSource/resolve/$ocrRevision/$remotePath")
        sha256.set(hash)
        outputFile.set(layout.buildDirectory.file("ocr/$fileName"))
    }

val ocrDownloads = listOf(
    registerOcrDownload("downloadOcrDetector", "detection/v3/det.onnx", "ppocrv3_mobile_det.onnx", "ee40e80071ba3a320d4efda75f3e22047a7d049e9bf7bcaaf9daea23fc21b935"),
    registerOcrDownload("downloadOcrRecognizer", "languages/eslav/rec.onnx", "ppocrv5_eslav_mobile_rec.onnx", "dc6bf0e855247decce214ba6dae5bc135fa0ad725a5918a7fcfb59fad6c9cdee"),
)

android {
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.ustno.keyboard"
        minSdk = 21
        targetSdk = 37
        versionCode = 4202
        versionName = "4.2"
        ndk {
            abiFilters.clear()
            abiFilters.addAll(listOf("arm64-v8a"))
        }
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = false
            isDebuggable = false
            isJniDebuggable = false
        }
        create("nouserlib") { // same as release, but does not allow the user to provide a library
            isMinifyEnabled = true
            isShrinkResources = false
            isDebuggable = false
            isJniDebuggable = false
        }
        debug {
            // "normal" debug has minify for smaller APK to fit the GitHub 25 MB limit when zipped
            // and for better performance in case users want to install a debug APK
            isMinifyEnabled = true
            isJniDebuggable = false
            applicationIdSuffix = ".debug"
        }
        create("runTests") { // build variant for running tests on CI that skips tests known to fail
            isMinifyEnabled = false
            isJniDebuggable = false
        }
        create("debugNoMinify") { // for faster builds in IDE
            isDebuggable = true
            isMinifyEnabled = false
            isJniDebuggable = false
            signingConfig = signingConfigs.getByName("debug")
            applicationIdSuffix = ".debug"
            isDefault = true
        }

        androidComponents.onVariants { variant: ApplicationVariant ->
            if (variant.buildType == "debug") {
                // got a little too big for GitHub after some dependency upgrades, so we remove the largest dictionary
                variant.androidResources.ignoreAssetsPatterns = listOf("main_ro.dict")
                variant.proguardFiles = emptyList()
                //noinspection ProguardAndroidTxtUsage we intentionally use the "normal" file here
                variant.proguardFiles.add(project.layout.buildDirectory.file(project.buildFile.parent + "/dontoptimize.pro"))
                variant.proguardFiles.add(project.layout.buildDirectory.file(project.buildFile.parent + "/proguard-rules.pro"))
            }
            variant.outputs.forEach { output ->
                if (output is com.android.build.api.variant.impl.VariantOutputImpl) {
                    output.outputFileName = "HeliBoard_${defaultConfig.versionName}-${variant.buildType}.apk"
                }
            }
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
        compose = true
    }

    externalNativeBuild {
        ndkBuild {
            path = File("src/main/jni/Android.mk")
        }
    }
    ndkVersion = "28.0.13004108"

    packaging {
        jniLibs {
            // shrinks APK by 3 MB, zipped size unchanged
            useLegacyPackaging = true
            // sherpa-onnx (speech) and onnxruntime-android (text scanning) both ship libonnxruntime.so, see docs/ocr-models.md
            pickFirsts += "lib/*/libonnxruntime.so"
            // our copy in src/main/jniLibs (see docs/ocr-models.md) wins over the one inside onnxruntime-android
            pickFirsts += "lib/*/libonnxruntime4j_jni.so"
        }
    }

    androidResources {
        // the speech model: read straight from the APK, which also needs it uncompressed to check its size
        noCompress += listOf("onnx", "tokens.txt")
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // see https://github.com/HeliBorg/HeliBoard/issues/477
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    namespace = "helium314.keyboard.latin"
    lint {
        abortOnError = true
    }
}

// Unit tests (and CI) use the runTests build type: it goes without the model, so they don't download it.
androidComponents.onVariants { variant: ApplicationVariant ->
    if (variant.buildType != "runTests") {
        val taskName = "collect" + variant.name.replaceFirstChar { it.uppercase() } + "ModelAssets"
        val collect = tasks.register<CollectModelAssets>(taskName) {
            subdir.set("models")
            modelFiles.from(modelDownloads.map { download -> download.flatMap { it.outputFile } })
        }
        checkNotNull(variant.sources.assets).addGeneratedSourceDirectory(collect, CollectModelAssets::outputDir)
        val collectOcr = tasks.register<CollectModelAssets>("collect" + variant.name.replaceFirstChar { it.uppercase() } + "OcrAssets") {
            subdir.set("ocr")
            modelFiles.from(ocrDownloads.map { download -> download.flatMap { it.outputFile } })
        }
        checkNotNull(variant.sources.assets).addGeneratedSourceDirectory(collectOcr, CollectModelAssets::outputDir)
    }
}

dependencies {
    // androidx
    implementation("androidx.core:core-ktx:1.17.0") // 1.18.0 requires minSdk 23
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.autofill:autofill:1.3.0")
    implementation("androidx.viewpager2:viewpager2:1.1.0")

    // kotlin
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")

    // compose
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
    implementation(platform("androidx.compose:compose-bom:2025.11.01")) // newer requires minSdk 23
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    "debugNoMinifyImplementation"("androidx.compose.ui:ui-tooling")
    implementation("androidx.navigation:navigation-compose:2.9.8")
    implementation("sh.calvin.reorderable:reorderable:3.1.0") // for easier re-ordering
    implementation("com.github.skydoves:colorpicker-compose:1.1.3") // for user-defined colors, newer requires minSdk 23

    // speech recognition: the AAR is downloaded and verified by downloadSherpaOnnx
    implementation(files(downloadSherpaOnnx.flatMap { it.outputFile }))

    // text scanning: same onnxruntime version as inside sherpa-onnx (1.28), so either libonnxruntime.so can be used
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.28.0")
    // camera for scanning text (1.4.x is the last line which supports minSdk 21)
    implementation("androidx.camera:camera-core:1.4.2")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")

    // test
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("junit:junit:4.13.2")
    testImplementation(kotlin("test"))
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit")
    testImplementation("org.mockito:mockito-core:5.23.0")
    testImplementation("org.robolectric:robolectric:4.16.1")
    testImplementation("androidx.test:runner:1.7.0")
    testImplementation("androidx.test:core:1.7.0")
}
