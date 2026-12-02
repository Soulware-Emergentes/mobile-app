plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * The settings a build takes from .env (see .env.example). Only what the app may reveal goes there:
 * an APK can be unpacked, so no secret, password or connection string ever does. The app reaches
 * the backend through sgt's BFF alone, which keeps the secrets and the tokens.
 */
fun setting(name: String): String =
    env.fetchOrNull(name)?.takeIf { it.isNotBlank() }
        ?: error("$name is not set: copy .env.example to .env at the project root and fill it in")

val bffUrl: String = setting("SGT_BFF_URL").trimEnd('/')
val mapTilesUrl: String = setting("SGT_MAP_TILES_URL")
val authScheme: String = setting("SGT_AUTH_SCHEME")

android {
    namespace = "lat.soulware.sgt"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "lat.soulware.sgt"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "BFF_URL", "\"$bffUrl\"")
        buildConfigField("String", "MAP_TILES_URL", "\"$mapTilesUrl\"")
        buildConfigField("String", "AUTH_SCHEME", "\"$authScheme\"")
        // The deep links staff sends the person back to, which the manifest claims for the app.
        manifestPlaceholders["authScheme"] = authScheme
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.browser)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.maplibre.android)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
