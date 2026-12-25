import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

val versionProps = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
// CI passes the workflow run number; local builds use 1.
val buildNumber = (System.getenv("BUILD_NUMBER") ?: "1").toInt()
// Release builds get their exact version from CI (APP_VERSION_NAME); other builds use the build number.
val appVersionName = System.getenv("APP_VERSION_NAME")
    ?: "${versionProps["VERSION_MAJOR"]}.${versionProps["VERSION_MINOR"]}.$buildNumber"

// Release signing comes from CI secrets. Without them the release build falls back to the
// committed debug keystore so the pipeline still produces an installable APK.
val releaseKeystore = System.getenv("SIGNING_KEYSTORE_PATH")?.let { file(it) }?.takeIf { it.exists() }
// The Play bundle is signed with its own upload key (Play App Signing re-signs it for users), so
// the GitHub APK keeps its signature. Without it, local play builds use the release config.
val playUploadKeystore = System.getenv("PLAY_UPLOAD_KEYSTORE_PATH")?.let { file(it) }?.takeIf { it.exists() }

android {
    namespace = "com.wesely.sudoku"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.wesely.sudoku"
        minSdk = 26
        targetSdk = 36
        versionCode = buildNumber
        versionName = appVersionName
    }

    signingConfigs {
        getByName("debug") {
            storeFile = rootProject.file("keystore/debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
        create("release") {
            if (releaseKeystore != null) {
                storeFile = releaseKeystore
                storePassword = System.getenv("SIGNING_STORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            } else {
                storeFile = rootProject.file("keystore/debug.keystore")
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
        if (playUploadKeystore != null) {
            create("playUpload") {
                storeFile = playUploadKeystore
                storePassword = System.getenv("PLAY_UPLOAD_STORE_PASSWORD")
                keyAlias = System.getenv("PLAY_UPLOAD_KEY_ALIAS")
                keyPassword = System.getenv("PLAY_UPLOAD_KEY_PASSWORD")
            }
        }
    }

    // Two ways the app is distributed (see docs/PLAY_STORE.md):
    //  - github: the APK on GitHub Releases. All variants are free, updates come from the in-app updater.
    //  - play:   the Google Play bundle. Jigsaw and Diagonal X are a one-time in-app purchase,
    //            updates come from Play, and there is no updater or install permission.
    flavorDimensions += "distribution"
    productFlavors {
        create("github") {
            dimension = "distribution"
            buildConfigField("String", "GITHUB_REPO", "\"wesely1996/sudoku\"")
            signingConfig = signingConfigs.getByName("release")
        }
        create("play") {
            dimension = "distribution"
            // One-time product to create in Play Console > Monetize > In-app products.
            buildConfigField("String", "PREMIUM_PRODUCT_ID", "\"premium_variants\"")
            signingConfig = signingConfigs.getByName(if (playUploadKeystore != null) "playUpload" else "release")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            resValue("string", "app_name", "Sudoku Dev")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Signed per flavor (productFlavors above).
            resValue("string", "app_name", "Sudoku")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.04.00")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.9")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.8.1")
    debugImplementation("androidx.compose.ui:ui-tooling")

    "playImplementation"("com.android.billingclient:billing-ktx:8.3.0")

    testImplementation("junit:junit:4.13.2")
}
