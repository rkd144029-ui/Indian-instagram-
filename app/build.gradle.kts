import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

android {
  namespace = "com.example"
  compileSdk { version = release(37) { minorApiLevel = 0 } }

  defaultConfig {
    applicationId = "com.aistudio.indianinstagram.vkrpzm"
    minSdk = 24
    targetSdk = 37
    versionCode = 1
    versionName = "1.0"

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = "upload"
      keyPassword = System.getenv("KEY_PASSWORD")
    }
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }

  buildTypes {
    release {
      isCrunchPngs = false
      isMinifyEnabled = false
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("release")
    }
    debug {
      // Do not remove or modify this signingConfig assignment. It is necessary for Android apps in
      // AI Studio.
      signingConfig = signingConfigs.getByName("debugConfig")
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Fail fast with a clear message on Debug/Release builds if Firebase config is missing or invalid
// (without breaking Gradle Sync or modifying AI Studio signingConfigs).
val verifyGoogleServicesConfig by tasks.registering {
  group = "verification"
  description = "Verifies app/google-services.json exists, is valid JSON, and matches applicationId."
  val configFile = layout.projectDirectory.file("google-services.json").asFile
  val expectedPackage = android.defaultConfig.applicationId ?: "com.aistudio.indianinstagram.vkrpzm"
  inputs.property("expectedPackage", expectedPackage)
  inputs.property("configPath", configFile.absolutePath)
  outputs.upToDateWhen { false }

  doLast {
    if (!configFile.exists() || configFile.length() == 0L || configFile.readText(Charsets.UTF_8).isBlank()) {
      throw GradleException(
        "Error: app/google-services.json is missing! " +
          "Real Firebase configuration is required for Firebase Auth, Google Sign-In, and Cloud Firestore. " +
          "Add your real app/google-services.json (for package '$expectedPackage'), OR on GitHub Actions set " +
          "the GOOGLE_SERVICES_JSON or GOOGLE_SERVICES_JSON_BASE64 repository secret under " +
          "Settings -> Secrets and variables -> Actions."
      )
    }
    val jsonText = configFile.readText(Charsets.UTF_8).removePrefix("\uFEFF")
    val parsed = try {
      @Suppress("UNCHECKED_CAST")
      groovy.json.JsonSlurper().parseText(jsonText) as? Map<String, Any?>
    } catch (e: Exception) {
      throw GradleException("Error: app/google-services.json is not valid JSON: ${e.message}")
    } ?: throw GradleException("Error: app/google-services.json must contain a JSON object.")

    @Suppress("UNCHECKED_CAST")
    val projectInfo = parsed["project_info"] as? Map<String, Any?> ?: emptyMap()
    val projectId = (projectInfo["project_id"]?.toString() ?: "").trim()
    val placeholders = setOf("remixed-project-id", "your-project-id", "your_project_id", "placeholder", "fake-project-id")
    if (projectId.isEmpty() || projectId.lowercase() in placeholders) {
      throw GradleException(
        "Error: app/google-services.json has a missing or placeholder project_id ('$projectId'). " +
          "Supply your real Firebase configuration."
      )
    }

    @Suppress("UNCHECKED_CAST")
    val clients = parsed["client"] as? List<Map<String, Any?>> ?: emptyList()
    val hasMatchingPackage = clients.any { client ->
      @Suppress("UNCHECKED_CAST")
      val clientInfo = client["client_info"] as? Map<String, Any?>
      @Suppress("UNCHECKED_CAST")
      val androidInfo = clientInfo?.get("android_client_info") as? Map<String, Any?>
      androidInfo?.get("package_name")?.toString() == expectedPackage
    }
    if (!hasMatchingPackage) {
      throw GradleException(
        "Error: app/google-services.json does not contain a Firebase client for package '$expectedPackage'."
      )
    }
  }
}

tasks.matching {
  it.name == "preDebugBuild" ||
    it.name == "preReleaseBuild" ||
    it.name == "processDebugGoogleServices" ||
    it.name == "processReleaseGoogleServices"
}.configureEach {
  dependsOn(verifyGoogleServicesConfig)
}

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  // implementation(libs.androidx.camera.camera2)
  // implementation(libs.androidx.camera.core)
  // implementation(libs.androidx.camera.lifecycle)
  // implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)
  // implementation(libs.androidx.room.ktx)
  // implementation(libs.androidx.room.runtime)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  // implementation(libs.firebase.ai)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.storage)
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  // implementation(libs.firebase.appcheck.recaptcha)
  // implementation(libs.firebase.appcheck.debug)
  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  // implementation(libs.logging.interceptor)
  // implementation(libs.moshi.kotlin)
  // implementation(libs.okhttp)
  // implementation(libs.play.services.location)
  // implementation(libs.retrofit)
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
  // "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}
