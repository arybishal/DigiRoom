import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
// Consistent release signing: keystore lives OUTSIDE the source tree at
// <project>/keystore/ (git-ignored, never in source zips). If absent (fresh
// clone elsewhere) release falls back to debug signing so it still builds,
// but only the real keystore makes APKs that update over previous releases.
val keystorePropsFile = rootProject.file("../keystore/keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}
val hasReleaseKeystore = keystorePropsFile.exists() &&
    rootProject.file("../keystore/${keystoreProps.getProperty("storeFile", "")}").exists()

android {
    namespace = "com.digitalroom.app"
    compileSdk = 35
    buildToolsVersion = "35.0.0"
    defaultConfig {
        applicationId = "com.digitalroom.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 15
        versionName = "0.9.4"
        // ONNX Runtime ships large native libs; phones only need ARM ABIs
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }
    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = rootProject.file("../keystore/${keystoreProps.getProperty("storeFile")}")
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        release {
            // R8: shrink/obfuscate/optimise. material-icons-extended alone
            // is thousands of unused icon classes without this. Keep rules
            // for ONNX/PdfBox/MLKit/WorkManager reflection+JNI live in
            // proguard-rules.pro. NOTE: verify a release build + smoke
            // BG Remover (ONNX), a PDF tool, Product Photo (ML Kit) and
            // automation/expiry workers before publishing.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = if (hasReleaseKeystore) signingConfigs.getByName("release")
                            else signingConfigs.getByName("debug")
        }
        debug {
            isMinifyEnabled = false
        }
    }
    // No dependency-info blob in the APK (smaller, one less startup parse).
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
    lint { checkReleaseBuilds = false; abortOnError = false }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}
dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    // Not used directly (no collectAsStateWithLifecycle), but pins
    // lifecycle 2.8.7 for activity-compose/core; removing it
    // downgrades transitives and breaks the offline build.
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("com.google.zxing:core:3.5.3") // QR generation for UTM links (v0.6)
    // Product Photo Enhancer: ML Kit subject segmentation cutout, model via Play services
    // (Background Remover itself uses only the downloadable ONNX models below)
    implementation("com.google.android.gms:play-services-mlkit-subject-segmentation:16.0.0-beta1")
    implementation("androidx.exifinterface:exifinterface:1.3.7")
    // Automation Recipes (v0.8): local scheduled generation
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    // BG Remover downloadable models (v0.8.1): MODNet / ORMBG / BEN2 ONNX inference
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")
    // PDF Tools: on-device PDF merge/split/edit/protect (Apache-2.0 PdfBox port)
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
