plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
}

android {
  namespace = "com.example.locallens"
  compileSdk = 36
  defaultConfig {
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    applicationId = "com.example.locallens"
    minSdk = 29
    targetSdk = 36
    versionCode = 4
    versionName = "1.3"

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

  packaging {
    resources {
      excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
  }
}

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

