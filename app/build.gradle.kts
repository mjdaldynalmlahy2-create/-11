import com.google.gms.googleservices.GoogleServicesPlugin.MissingGoogleServicesStrategy

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
  alias(libs.plugins.google.devtools.ksp)
  alias(libs.plugins.secrets)
  alias(libs.plugins.google.services)
}

val appVersionCode = providers.gradleProperty("appVersionCode").orNull?.toIntOrNull() ?: 20007
val appVersionName = providers.gradleProperty("appVersionName").orNull ?: "2.0.7"

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.familyexpenses.mjkxqr"
    minSdk = 24
    targetSdk = 36
    versionCode = appVersionCode
    versionName = appVersionName

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  // Do not remove or modify these signingConfigs. They are necessary for building, installing,
  // and updating Android apps in AI Studio.
  signingConfigs {
    create("release") {
      val keystorePath = System.getenv("KEYSTORE_PATH") ?: "${rootDir}/my-upload-key.jks"
      storeFile = file(keystorePath)
      storePassword = System.getenv("STORE_PASSWORD")
      keyAlias = System.getenv("KEY_ALIAS") ?: "upload"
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
      isCrunchPngs = true
      isMinifyEnabled = true
      isShrinkResources = true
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
  androidResources {
    localeFilters += listOf("ar", "en")
  }
  packaging {
    jniLibs {
      useLegacyPackaging = false
    }
    resources {
      excludes += setOf(
        "DebugProbesKt.bin",
        "kotlin-tooling-metadata.json",
        "META-INF/INDEX.LIST",
        "META-INF/DEPENDENCIES",
        "META-INF/LICENSE*",
        "META-INF/NOTICE*",
        "META-INF/*.version",
        "google/protobuf/*.proto",
        "google/apps/**/*.proto"
      )
    }
  }
  testOptions {
    unitTests {
      isIncludeAndroidResources = true
      all {
        // Robolectric's default repo1.maven.org endpoint intermittently returns 404
        // for checksum sidecars. Use Maven Central's canonical Apache endpoint.
        it.systemProperty("robolectric.dependency.repo.url", "https://repo.maven.apache.org/maven2")
        it.systemProperty("robolectric.dependency.repo.id", "mavenCentral")
      }
    }
  }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

// Room exports its schema JSON here on every build. Commit the generated files:
// they are the source of truth for writing and reviewing migrations.
ksp {
  arg("room.schemaLocation", "$projectDir/schemas")
  arg("room.generateKotlin", "true")
}

// Configure the Secrets Gradle Plugin to use .env and .env.example files
// to match the convention used in Web projects.
secrets {
  propertiesFileName = ".env"
  defaultPropertiesFileName = ".env.example"
  ignoreList.add("FIREBASE_APPCHECK_DEBUG_TOKEN")
}

googleServices { missingGoogleServicesStrategy = MissingGoogleServicesStrategy.WARN }

// Some unused dependencies are commented out below instead of being removed.
// This makes it easy to add them back in the future if needed.
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(platform(libs.firebase.bom))
  // implementation(libs.accompanist.permissions)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.biometric)
  implementation(libs.androidx.camera.camera2)
  implementation(libs.androidx.camera.core)
  implementation(libs.androidx.camera.lifecycle)
  implementation(libs.androidx.camera.view)
  implementation(libs.androidx.compose.material.icons.core)
  // Replaced 84 MB material-icons-extended artifact with minimal local AppIcons subset for fast installs.
  // implementation(libs.androidx.compose.material.icons.extended)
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
  implementation(libs.androidx.room.ktx)
  implementation(libs.androidx.room.runtime)
  implementation(libs.androidx.work.runtime.ktx)
  implementation(libs.coil.compose)
  // implementation(libs.converter.moshi)
  implementation(libs.firebase.ai)
  implementation(libs.firebase.firestore)
  implementation(libs.firebase.auth)
  implementation(libs.androidx.credentials)
  implementation(libs.androidx.credentials.play.services)
  implementation(libs.googleid)
  implementation(libs.firebase.appcheck.recaptcha)
  implementation(libs.firebase.appcheck.debug)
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
  "ksp"(libs.androidx.room.compiler)
  // "ksp"(libs.moshi.kotlin.codegen)
}

// رفع إجباري للتبعيات العابرة التي تحمل ثغرات معروفة (Critical/High) كما رصدها فحص OSV.
// نستخدم eachDependency لا force المطلق: يحافظ على نوع الحزمة (-jre تبقى -jre، -android تبقى -android)
// فلا ينكسر lint ولا أدوات AGP، مع رفع الحد الأدنى إلى الإصدار المُصلَح.
configurations.all {
  resolutionStrategy.eachDependency {
    // ملاحظة مهمة: Firebase BOM يدير إصدارات netty/guava/bouncycastle، لذلك requested.version
    // يكون null لهذه التبعيات العابرة. أي شرط على الإصدار لن يتحقق أبداً — لذا القواعد غير مشروطة.
    if (requested.group == "io.netty" && requested.name.startsWith("netty-")) {
      // netty-handler 4.1.93/4.1.110 مصابة بثغرة CRITICAL (SNI Routing Bypass).
      useVersion("4.1.137.Final")
    }
    if (requested.group == "org.bouncycastle" && requested.name.startsWith("bc")) {
      // bcprov/bcpkix/bcutil 1.79 و 1.81 مصابة بثغرتين CRITICAL (GOST keystream، Name Constraints bypass).
      useVersion("1.85")
    }
    if (requested.group == "com.google.guava" && requested.name == "guava") {
      // guava ≤33.6 مصابة بثغرة HIGH (إساءة تحكم بالذاكرة عند فك التسلسل).
      val v = requested.version.orEmpty()
      // غير مشروط: نرفع أي إصدار قديم، مع الحفاظ على نوع الحزمة.
      if (!v.startsWith("33.7.2")) {
        useVersion(if (v.endsWith("-android")) "33.7.2-android" else "33.7.2-jre")
      }
    }
    if (requested.group == "org.apache.commons" && requested.name == "commons-lang3") {
      // 3.16.0 مصابة بـMODERATE (Uncontrolled Recursion).
      useVersion("3.18.0")
    }
    if (requested.group == "org.apache.httpcomponents" && requested.name == "httpclient") {
      // 4.5.6 مصابة بـMODERATE (XSS).
      useVersion("4.5.13")
    }
  }
}
