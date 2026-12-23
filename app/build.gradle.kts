import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

/** Release signing settings, kept outside the project folder. Empty until the key itself exists. */
val releaseKey = Properties().apply {
    val settings = rootProject.file("../MobiSmish-keys/keystore.properties")
    if (settings.exists()) settings.inputStream().use { load(it) }
    if (getProperty("storeFile")?.let { file(it).exists() } != true) clear()
}

android {
    namespace = "com.mobismish.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.mobismish.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 6
        versionName = "1.2"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
    }

    // One APK for each processor type, because ONNX Runtime is large.
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "armeabi-v7a")
            isUniversalApk = false
        }
    }

    signingConfigs {
        if (releaseKey.isNotEmpty()) {
            create("release") {
                storeFile = file(releaseKey.getProperty("storeFile"))
                storePassword = releaseKey.getProperty("storePassword")
                keyAlias = releaseKey.getProperty("keyAlias")
                keyPassword = releaseKey.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro",
            )
            // The real key lives outside the project (see releaseKey), so it can never reach git.
            // Without it, for example on someone else's computer, the debug key is used instead.
            signingConfig = if (releaseKey.isNotEmpty()) signingConfigs.getByName("release")
            else signingConfigs.getByName("debug")
        }
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.maxHeapSize = "1536m"
            it.systemProperty("evaluate", providers.gradleProperty("evaluate").getOrElse("false"))
            it.systemProperty("screenshots", rootProject.file("docs/screenshots").path)
        }
    }

    androidResources {
        generateLocaleConfig = true
        // Stored uncompressed so that the model can be read straight from the APK.
        noCompress += "onnx"
    }

    // Messages with the answers Python gave, used by the PC tests and the phone tests.
    sourceSets {
        getByName("test").resources.directories.add("src/sharedTest/resources")
        getByName("androidTest").resources.directories.add("src/sharedTest/resources")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2025.12.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core:1.7.8")

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.12.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("androidx.navigation:navigation-compose:2.9.6")

    implementation("androidx.room:room-runtime:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")

    // The same version as in the training notebook.
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.32.0")

    testImplementation("junit:junit:4.13.2")
    // Runs the real screens, database and SMS code on the PC, without a phone.
    testImplementation("org.robolectric:robolectric:4.18.1")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation(platform("androidx.compose:compose-bom:2025.12.00"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    // The PC version of the same runtime, so that the tests use the real model.
    testImplementation("com.microsoft.onnxruntime:onnxruntime:1.32.0")

    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
