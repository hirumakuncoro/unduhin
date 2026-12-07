plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Sumber versi tunggal: tag git vMAJOR.MINOR.PATCH, dikirim CI lewat -PversionName.
// versionCode = MAJOR*10000 + MINOR*100 + PATCH, jadi selalu naik selama versi semantik naik.
// Build lokal tanpa -PversionName memakai 0.0.0-dev / kode 1.
val (appVersionName, appVersionCode) = providers.gradleProperty("versionName").orNull.let { v ->
    if (v == null) "0.0.0-dev" to 1 else {
        val m = Regex("""(\d+)\.(\d+)\.(\d+)""").matchEntire(v)
            ?: throw GradleException("versionName harus MAJOR.MINOR.PATCH, dapat: '$v'")
        val (major, minor, patch) = m.destructured.toList().map { it.toInt() }
        require(minor < 100 && patch < 100) { "MINOR dan PATCH harus < 100 agar versionCode tetap berurutan" }
        require(major + minor + patch > 0) { "Versi 0.0.0 tidak valid" }
        v to major * 10000 + minor * 100 + patch
    }
}

android {
    namespace = "id.unduhin.app"
    compileSdk { version = release(37) { minorApiLevel = 2 } }

    defaultConfig {
        applicationId = "id.unduhin.app"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
        ndk { abiFilters += "arm64-v8a" }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    // Android 10+ hanya mengizinkan exec dari nativeLibraryDir; .so harus diekstrak ke disk.
    packaging { jniLibs { useLegacyPackaging = true } }

    buildFeatures { compose = true }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.12.00"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.0")
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20250517")
}
