plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Signing settings come from the environment first (CI exports them after decoding the
// keystore secret) and fall back to a Gradle property, so a local override can live in
// ~/.gradle/gradle.properties instead of anywhere inside the repo.
fun signingSetting(envName: String, propertyName: String): String? =
    providers.environmentVariable(envName)
        .orElse(providers.gradleProperty(propertyName))
        .orNull
        ?.takeIf { it.isNotBlank() }

fun keystoreFile(envName: String, propertyName: String, what: String): File? {
    val file = signingSetting(envName, propertyName)?.let(::file) ?: return null
    // Falling back here would silently sign with the wrong key, so a configured-but-missing
    // keystore is a hard error.
    require(file.isFile) {
        "$what keystore not found at ${file.absolutePath}. Fix or unset $envName / $propertyName."
    }
    return file
}

val debugKeystore = keystoreFile("MINIGAMES_DEBUG_KEYSTORE", "minigames.debug.keystore", "Debug")
val releaseKeystore = keystoreFile("MINIGAMES_RELEASE_KEYSTORE", "minigames.release.keystore", "Release")

android {
    namespace = "pe.net.libre.minigames"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "pe.net.libre.minigames"
        minSdk = 32
        targetSdk = 37
        versionCode = 1
        // The default version must be a literal: the Play workflow reads it from this file.
        versionName = "1.0"

        // Play alpha builds need a fresh code for every upload. Ordinary builds do not
        // supply this property and keep the literal version above.
        providers.gradleProperty("playVersionCode").orNull?.let { value ->
            val code = value.toIntOrNull()
            require(code != null && code in 1..2_100_000_000) {
                "playVersionCode must be an integer between 1 and 2100000000"
            }
            versionCode = code
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // Without a shared debug key, every CI runner signs with a fresh one, and an APK from
        // a PR build cannot be installed over a locally built one. Optional: with no keystore
        // configured, AGP's per-machine key is used.
        getByName("debug") {
            if (debugKeystore != null) {
                storeFile = debugKeystore
                storePassword = signingSetting("MINIGAMES_DEBUG_KEYSTORE_PASSWORD", "minigames.debug.keystore.password") ?: "android"
                keyAlias = signingSetting("MINIGAMES_DEBUG_KEY_ALIAS", "minigames.debug.key.alias") ?: "androiddebugkey"
                keyPassword = signingSetting("MINIGAMES_DEBUG_KEY_PASSWORD", "minigames.debug.key.password") ?: "android"
            }
        }

        // No fallback: with no keystore the config is absent and the release stays unsigned,
        // which the Play workflow treats as a failure.
        if (releaseKeystore != null) {
            create("release") {
                storeFile = releaseKeystore
                storePassword = signingSetting("MINIGAMES_RELEASE_KEYSTORE_PASSWORD", "minigames.release.keystore.password")
                keyAlias = signingSetting("MINIGAMES_RELEASE_KEY_ALIAS", "minigames.release.key.alias")
                keyPassword = signingSetting("MINIGAMES_RELEASE_KEY_PASSWORD", "minigames.release.key.password")
            }
        }
    }

    buildTypes {
        // Debug builds install next to the Play version, with their own data, so a phone with
        // the store app can still run local builds.
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":core:data"))
    implementation(project(":core:ui"))
    // Every game in the catalog. Add a line here and an entry in Catalog.kt for a new game.
    implementation(project(":games:slidepuzzle"))
    implementation(project(":games:minesweeper"))
    implementation(project(":games:asteroids"))
    implementation(project(":games:pipes"))
    implementation(project(":games:sinkingmine"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
