import java.util.Properties

plugins {
    // No kotlin-android plugin: AGP 9 brings Kotlin support built in and
    // rejects the standalone plugin outright.
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Read at configure time; absent on a machine that has no signing key, in
// which case release simply is not buildable there rather than failing loudly.
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

// Obtainium decides whether an update exists by comparing versionName between
// releases, so a tagged build has to carry the tag's version rather than
// whatever was last hardcoded here. Local builds keep the fallback.
// HEADROOM_VERSION wins: GITHUB_REF_NAME is the Actions runtime's name for the
// ref that TRIGGERED the run, and no actions/checkout `ref:` override changes
// it. Under workflow_dispatch that is the branch the run was launched from,
// not the tag typed into the input, so the release workflow sets
// HEADROOM_VERSION explicitly and this falls back to GITHUB_REF_NAME only for
// a plain tag push or a local build, where the two already agree.
val taggedVersion: String? = (System.getenv("HEADROOM_VERSION") ?: System.getenv("GITHUB_REF_NAME"))
    ?.removePrefix("v")
    ?.takeIf { Regex("""^\d+\.\d+\.\d+$""").matches(it) }

val appVersionName: String = taggedVersion ?: "0.1.0"

val appVersionCode: Int = appVersionName.split(".").let { parts ->
    parts[0].toInt() * 10_000 + parts[1].toInt() * 100 + parts[2].toInt()
}

android {
    namespace = "dev.andrii.headroom"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "dev.andrii.headroom"
        minSdk = 31
        targetSdk = 37
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        if (keystoreProperties.getProperty("storeFile") != null) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // So a debug build installs beside a release one rather than
            // replacing it. Pairing a test build against a laptop relay should
            // not cost you the app you actually use.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            // Not debuggable: this build holds a live credential, and a
            // debuggable app lets anyone with adb run code as it and ask the
            // Keystore to decrypt.
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin { jvmToolchain(25) }

dependencies {
    implementation(project(":domain"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.core)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.auth)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.json)
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.zxingcpp.android)

    // Not kotlin("test"): AGP 9 supplies Kotlin without the standalone
    // plugin, so neither the version nor the framework variant gets
    // resolved for us. Naming the JUnit variant does both.
    testImplementation(libs.kotlin.test.junit)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.kotlinx.coroutines.test)
}
