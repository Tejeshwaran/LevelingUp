// Build settings for the Leveling Up Android app: SDK levels, server address, libraries.
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Server address. Debug default reaches the laptop from the emulator (10.0.2.2 = the PC).
// Override without editing code: gradlew assembleDebug -Plevelingup.serverUrl=https://...
val debugServerUrl = (findProperty("levelingup.serverUrl") as String?) ?: "http://10.0.2.2:3000"
// The release APK talks to the live server named in shared/server.json (same file the Windows app reads).
val releaseServerUrl = (findProperty("levelingup.releaseServerUrl") as String?)
    ?: Regex("\"production_url\"\\s*:\\s*\"([^\"]+)\"").find(file("$rootDir/../shared/server.json").readText())!!.groupValues[1]

// Signing key for the release APK. It lives outside the project (never in git):
// %USERPROFILE%\.levelingup\keystore.properties with storeFile, storePassword, keyAlias, keyPassword.
val keystoreProps = Properties().apply {
    val f = file("${System.getProperty("user.home")}/.levelingup/keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.example.levelingup"

    // Same SDK setup as MorningRoutine: AndroidX 2026.08 needs compileSdk 37.
    compileSdk = 37
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "com.example.levelingup"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (keystoreProps.getProperty("storeFile") != null) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            isMinifyEnabled = false
            buildConfigField("String", "SERVER_URL", "\"$debugServerUrl\"")
        }
        release {
            // No shrinking: the APK is only sideloaded, and shrinking can break JSON and Retrofit at run time.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("String", "SERVER_URL", "\"$releaseServerUrl\"")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    // The /shared folder (mission, rules, scenarios, ...) is packed into the app as assets.
    sourceSets {
        getByName("main") {
            assets.directories += "$rootDir/../shared"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            isReturnDefaultValues = true
        }
    }

    lint {
        abortOnError = false
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)

    // QR: CameraX frames, ML Kit reads codes on the phone (model bundled, free, offline), ZXing draws the printable code.
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.truth)
    testImplementation(libs.robolectric)
}
