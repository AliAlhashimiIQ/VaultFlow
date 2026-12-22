import com.android.build.api.variant.ResValue

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.roborazzi)
}

val baseId = "com.aistudio.financetracker.xpqz"

fun setting(name: String, fallback: String) = providers.gradleProperty("vaultflow.$name").getOrElse(fallback)

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = baseId
    minSdk = 26
    targetSdk = 36
    versionCode = 2
    versionName = "2.0"
    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  androidResources { localeFilters += listOf("en", "ar") }

  signingConfigs {
    create("release") {
      storeFile = file(System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks")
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

  // Two editions of one app. Google Play does not allow outside payment for in-app features,
  // so the edition sold by hand must never be uploaded there, and the other way round.
  flavorDimensions += "store"
  productFlavors {
    create("direct") {
      dimension = "store"
      // Its own package, so its signing key never clashes with the one Google Play uses.
      applicationIdSuffix = ".direct"
      buildConfigField("String", "DIRECT_PRICE", "\"${setting("directPrice", "25,000 IQD")}\"")
      buildConfigField("String", "SALES_URL", "\"${setting("salesUrl", "")}\"")
      buildConfigField("String", "LICENSE_PUBLIC_KEY", "\"${setting("licensePublicKey", "")}\"")
    }
    create("play") {
      dimension = "store"
      buildConfigField("String", "LICENSE_PUBLIC_KEY", "\"\"")
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
      signingConfig = signingConfigs.getByName("release")
    }
    // The release build with a test signature. Installs next to the real app.
    create("preview") {
      initWith(getByName("release"))
      applicationIdSuffix = ".preview"
      signingConfig = signingConfigs.getByName("debugConfig")
      matchingFallbacks += "release"
    }
    debug { signingConfig = signingConfigs.getByName("debugConfig") }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
    resValues = true
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all {
        it.maxHeapSize = "2g"
        it.maxParallelForks = 3
      }
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Shortcuts need the final package name as a resource.
androidComponents.onVariants { variant ->
  variant.resValues.put(variant.makeResValueKey("string", "application_id"), variant.applicationId.map { ResValue(it) })
}

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.core.splashscreen)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.work.runtime)
  implementation(libs.kotlinx.coroutines.android)
  "playImplementation"(libs.billing)
  ksp(libs.androidx.room.compiler)

  testImplementation(platform(libs.androidx.compose.bom))
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  testImplementation(libs.roborazzi)
  testImplementation(libs.roborazzi.compose)
  testImplementation(libs.roborazzi.junit.rule)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
}
