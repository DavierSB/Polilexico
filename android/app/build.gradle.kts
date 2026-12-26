import com.android.build.api.variant.FilterConfiguration
import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
}

val appVersionCode = 35
val appVersionName = "2.0.1"

val abiCodes = mapOf("armeabi-v7a" to 1, "arm64-v8a" to 2)
val playCode = 9

val debugCopy = providers.gradleProperty("debugCopy").getOrElse("a")

android {
  namespace = "app.lexico"
  compileSdk = 36
  defaultConfig {
    applicationId = "app.lexico"
    minSdk = 24
    targetSdk = 36
    versionCode = appVersionCode
    versionName = appVersionName
    manifestPlaceholders["appLabel"] = "@string/app_name"
    buildConfigField("boolean", "SELF_UPDATE", "true")
  }
  signingConfigs {
    releaseKey()?.let { key ->
      create("release") {
        storeFile = file(key.getProperty("storeFile"))
        storePassword = key.getProperty("storePassword")
        keyAlias = key.getProperty("keyAlias")
        keyPassword = key.getProperty("keyPassword")
      }
    }
  }
  buildTypes {
    debug {
      applicationIdSuffix = ".debug.$debugCopy"
      manifestPlaceholders["appLabel"] = "Poliléxico ${debugCopy.uppercase()}"
    }
    release {
      isMinifyEnabled = false
      signingConfig = signingConfigs.findByName("release")
    }
    create("play") {
      initWith(getByName("release"))
      matchingFallbacks += "release"
      buildConfigField("boolean", "SELF_UPDATE", "false")
    }
  }
  splits {
    abi {
      isEnable = true
      reset()
      include(*abiCodes.keys.toTypedArray())
      isUniversalApk = true
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  androidResources {
    noCompress += "xz"
  }
  packaging {
    jniLibs {
      useLegacyPackaging = true
      excludes += listOf("lib/x86/**", "lib/x86_64/**")
    }
  }
}

kotlin {
  jvmToolchain(17)
}

androidComponents {
  onVariants { variant ->
    variant.outputs.forEach { output ->
      val abi = output.filters.find { it.filterType == FilterConfiguration.FilterType.ABI }?.identifier
      val extra = if (variant.buildType == "play") playCode else abiCodes[abi] ?: 0
      output.versionCode.set(appVersionCode * 10 + extra)
    }
  }
}

dependencies {
  implementation(project(":model"))
  implementation(project(":game"))
  implementation(project(":ui:common"))
  implementation(project(":ui:board"))
  implementation(project(":ui:modes:classic"))
  implementation(project(":ui:modes:duplicate"))
  implementation(project(":ui:modes:analysis"))
  implementation(project(":ui:games"))
  implementation(project(":ui:modes:recall"))
  implementation(project(":ui:modes:sprint"))
  implementation(project(":ui:modes:anagram"))
  implementation(project(":ui:modes:lists"))
  implementation(project(":ui:modes:polidup"))
  implementation(project(":sounds"))

  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.compose.foundation)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.work.runtime)
  implementation(libs.okhttp)
  testImplementation(libs.junit)
}

fun releaseKey(): Properties? =
  rootProject.file("keystore.properties").takeIf { it.exists() }
    ?.let { file -> Properties().apply { file.inputStream().use(::load) } }
