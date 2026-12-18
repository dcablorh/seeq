import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

val clipRevision = "6b7c523703ae26e39be4b03774966f8571c7f523"
val clipModels = mapOf(
  "vision" to "583fd1110a514667812fee7d684952aaf82a99b959760c8d7dca7e0ab9839299",
  "text" to "73baab855d406190da9faa498cfedf65f15cf309f4cc7385b7b032e6d08e5c3a",
)
val clipAssets = layout.buildDirectory.dir("generated/clipAssets")
val prepareClipAssets = tasks.register("prepareClipAssets") {
  val revision = clipRevision
  val models = clipModels
  val output = clipAssets.get().asFile
  val offline = gradle.startParameter.isOffline
  inputs.property("revision", revision)
  inputs.property("modelHashes", models)
  outputs.dir(output)
  doLast {
    val directory = output.resolve("clip")
    directory.mkdirs()
    fun sha256(file: File): String {
      val digest = MessageDigest.getInstance("SHA-256")
      file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
          val count = input.read(buffer)
          if (count < 0) break
          digest.update(buffer, 0, count)
        }
      }
      return digest.digest().joinToString("") { "%02x".format(it) }
    }
    for ((tower, hash) in models) {
      val target = directory.resolve("clip-vit-b32-$tower-q8.onnx")
      if (target.isFile && sha256(target) == hash) continue
      check(!offline) { "Run :app:prepareClipAssets online once to cache the visual model." }
      val part = directory.resolve("${target.name}.part")
      try {
        val source = "https://huggingface.co/Xenova/clip-vit-base-patch32/resolve/$revision/onnx/${tower}_model_quantized.onnx"
        val connection = URI(source).toURL().openConnection()
        connection.connectTimeout = 30_000
        connection.readTimeout = 60_000
        connection.getInputStream().use { input -> part.outputStream().use { input.copyTo(it) } }
        check(sha256(part) == hash) { "Checksum mismatch for ${target.name}" }
        Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
      } finally {
        part.delete()
      }
    }
  }
}

android {
  namespace = "com.example.locallens"
  compileSdk = 36
  defaultConfig {
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    applicationId = "com.example.locallens"
    minSdk = 29
    targetSdk = 36
    versionCode = 5
    versionName = "1.4"

    // ONNX Runtime ships native code for every phone architecture; keeping only 64-bit ARM (nearly every phone
    // made in the last several years) removes most of the download.
    ndk { abiFilters += "arm64-v8a" }
  }

  buildTypes {
    debug {
      // Test installs never replace the released app.
      if (providers.gradleProperty("seeqOfflineReview").orNull == "true") {
        applicationIdSuffix = ".offlinereview"
        versionNameSuffix = "-offline-review"
      } else if (providers.gradleProperty("seeqNotebookReview").orNull == "true") {
        applicationIdSuffix = ".notebookreview"
        versionNameSuffix = "-notebook-review"
      }
    }
    release {
      // Signed with the local debug key so the APK installs on a phone. Fine for sideloading, not for the Play Store.
      signingConfig = signingConfigs.getByName("debug")
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    aidl = false
    buildConfig = false
    shaders = false
  }
  sourceSets.getByName("main").assets.srcDir(clipAssets.get().asFile)

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

tasks.named("preBuild") { dependsOn(prepareClipAssets) }

kotlin {
  jvmToolchain(17)
}

dependencies {
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.foundation)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Background indexing
  implementation(libs.androidx.work.runtime.ktx)

  // Bundled on-device Latin OCR, independent of the downloadable CLIP model.
  implementation("com.google.mlkit:text-recognition:16.0.1")

  // On-device CLIP (text + image embeddings) run through ONNX Runtime
  implementation(libs.onnxruntime.android)
  // The JVM has no org.json (Android ships it); the tokenizer test loads the real vocabulary file.
  testImplementation(libs.org.json)
}

