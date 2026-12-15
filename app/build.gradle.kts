import java.io.File
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("app.cash.paparazzi")
}

import java.util.Properties

val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

// Signing comes from keystore.properties locally, or from environment variables in CI.
// The key itself is never committed.
val signingStore = keystoreProps.getProperty("storeFile") ?: System.getenv("KEYSTORE_PATH")
val signingStorePassword = keystoreProps.getProperty("storePassword") ?: System.getenv("KEYSTORE_PASSWORD")
val signingAlias = keystoreProps.getProperty("keyAlias") ?: System.getenv("KEY_ALIAS")
val signingKeyPassword = keystoreProps.getProperty("keyPassword") ?: System.getenv("KEY_PASSWORD")
val signingFile: File? = signingStore?.let { name ->
    listOf(rootProject.file(name), rootProject.file("app/$name")).firstOrNull { it.exists() }
}
val canSign = signingFile != null

android {
    namespace = "com.rafiq.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.rafiq.app"
        minSdk = 29
        targetSdk = 34
        versionCode = 7
        versionName = "1.6"
        resourceConfigurations += listOf("ar")
        vectorDrawables.useSupportLibrary = true
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
    }

    buildTypes {
        debug { isMinifyEnabled = false }
        release {
            // R8 stays off: the PDF library fails R8 with missing-class errors.
            // Turn it on once that is resolved; see docs/REPORT.md.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (canSign) {
                signingConfig = signingConfigs.create("release") {
                    storeFile = signingFile
                    storePassword = signingStorePassword
                    keyAlias = signingAlias
                    keyPassword = signingKeyPassword
                }
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { viewBinding = true }
    packaging {
        resources.excludes += setOf(
            "META-INF/*.kotlin_module",
            "META-INF/versions/9/OSGI-INF/MANIFEST.MF",
            // Post-quantum tables pulled in by the PDF library's crypto dependency.
            // They are never loaded for text extraction and cost about 7 MB.
            "org/bouncycastle/**"
        )
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.fragment:fragment-ktx:1.8.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.activity:activity-ktx:1.9.1")
    implementation("androidx.documentfile:documentfile:1.0.1")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("com.github.adaptech-cz.Tesseract4Android:tesseract4android:4.7.0")
    testImplementation("junit:junit:4.13.2")
}
