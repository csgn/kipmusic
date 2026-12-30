import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import java.time.Duration

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room3)
}

val keystore: String? = System.getenv("KIP_KEYSTORE_FILE")

android {
    namespace = "dev.kipmusic"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "dev.kipmusic"
        minSdk = 29
        targetSdk = 36
        versionName = "0.23.0"
        // Only a higher number is installed over the last one. It follows the name, so every build of a version has the same.
        versionCode = versionName!!.split('.').fold(0) { all, part -> all * 1000 + part.toInt() }
        // The downloader carries Python with it. Every processor type adds more than 30 MB to the APK.
        ndk { abiFilters += "arm64-v8a" }
    }

    signingConfigs {
        if (keystore != null) {
            create("personal") {
                storeFile = file(keystore)
                storePassword = System.getenv("KIP_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KIP_KEY_ALIAS")
                keyPassword = System.getenv("KIP_KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Without the personal key the debug key is used. A debug build runs noticeably slower on a phone.
            signingConfig = signingConfigs.findByName("personal") ?: signingConfigs.getByName("debug")
        }
    }

    buildFeatures { compose = true }

    // The downloader runs its own programs as files, it cannot run them from inside a compressed APK.
    packaging { jniLibs.useLegacyPackaging = true }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all {
            it.testLogging.exceptionFormat = TestExceptionFormat.FULL
            // A test that hangs in the cloud is found by its missing end.
            if (System.getenv("CI") != null) it.testLogging.events("started", "passed", "failed")
            // The checks of every screen take several minutes on a small machine.
            it.timeout = Duration.ofMinutes(15)
            it.maxHeapSize = "2g"
            it.maxParallelForks = 3
            it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            it.systemProperty(
                "robolectric.dependency.repo.url",
                "https://maven-central.storage-download.googleapis.com/maven2",
            )
        }
    }
}

room3 { schemaDirectory("$projectDir/schemas") }

dependencies {
    implementation(project(":core"))

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.compose)
    implementation(libs.coil)
    implementation(libs.coil.video)
    implementation(libs.maplibre)
    implementation(libs.filament)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)
    implementation(libs.media3.inspector)

    implementation(libs.camera.camera2)
    implementation(libs.camera.video)
    implementation(libs.camera.view)
    implementation(libs.youtubedl)

    implementation(libs.room3.runtime)
    ksp(libs.room3.compiler)
    implementation(libs.datastore)
    implementation(libs.coroutines.android)
    implementation(libs.coroutines.guava)

    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
    testImplementation(kotlin("test"))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.test.core)
    testImplementation(libs.test.junit)
    testImplementation(libs.media3.test)
    testImplementation(libs.media3.test.core)
    testImplementation(libs.coroutines.test)
}
