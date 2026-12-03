import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

/**
 * The settings a build takes from .env (see .env.example). Only what the app may reveal goes there:
 * an APK can be unpacked, so do not put passwords, client secrets or connection strings here.
 */
fun setting(name: String): String =
    env.fetchOrNull(name)?.takeIf { it.isNotBlank() }
        ?: error("$name is not set: copy .env.example to .env at the project root and fill it in")

val publicSettings = mapOf(
    "STAFF_ISSUER" to setting("SGT_STAFF_ISSUER"),
    "STAFF_CLIENT_ID" to setting("SGT_STAFF_CLIENT_ID"),
    "AUTH_REDIRECT_URI" to setting("SGT_AUTH_REDIRECT_URI"),
    "LOGOUT_REDIRECT_URI" to setting("SGT_LOGOUT_REDIRECT_URI"),
    "SGT_API_URL" to setting("SGT_API_URL"),
    "SGT_API_AUDIENCE" to setting("SGT_API_AUDIENCE"),
    "BENEFICIARIOS_API_URL" to setting("SGT_BENEFICIARIOS_API_URL"),
    "BENEFICIARIOS_API_AUDIENCE" to setting("SGT_BENEFICIARIOS_API_AUDIENCE"),
    "MAP_TILES_URL" to setting("SGT_MAP_TILES_URL"),
)

val loginRedirect = publicSettings.getValue("AUTH_REDIRECT_URI")
require(loginRedirect == "lat.soulware.sgt:/callback") {
    "SGT_AUTH_REDIRECT_URI must match the Staff registration: lat.soulware.sgt:/callback"
}
require(publicSettings.getValue("LOGOUT_REDIRECT_URI") == "lat.soulware.sgt:/logout") {
    "SGT_LOGOUT_REDIRECT_URI must match the Staff registration: lat.soulware.sgt:/logout"
}

for (name in listOf("STAFF_ISSUER", "SGT_API_URL", "BENEFICIARIOS_API_URL", "MAP_TILES_URL")) {
    val value = publicSettings.getValue(name)
    val uri = runCatching { URI(value.replace("{z}", "0").replace("{x}", "0").replace("{y}", "0")) }
        .getOrNull()
    require(uri != null && uri.host != null && uri.rawUserInfo == null && uri.rawQuery == null && uri.fragment == null) {
        "$name must be a public URL without credentials, query parameters or fragments"
    }
    require(uri.scheme == "https" || uri.scheme == "http" && uri.host in setOf("localhost", "10.0.2.2")) {
        "$name requires HTTPS except for local debug services"
    }
    require(name == "MAP_TILES_URL" || uri.rawPath in setOf("", "/")) { "$name must be a service origin" }
}

fun javaLiteral(value: String): String {
    require(value.none(Char::isISOControl)) { "Public settings cannot contain control characters" }
    return "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""
}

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

        publicSettings.forEach { (name, value) -> buildConfigField("String", name, javaLiteral(value)) }
        manifestPlaceholders["appAuthRedirectScheme"] = loginRedirect.substringBefore(':')
    }

    buildTypes {
        release {
            // Off: optimizing only androidx, kotlin and kotlinx (the template's packageScope) let R8
            // hide Kotlin classes OkHttp extends, and the release build crashed on launch with an
            // IllegalAccessError. Turning it back on needs whole-app optimization with keep rules for
            // Retrofit, kotlinx.serialization, AppAuth and MapLibre, tested on the release APK.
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
    implementation(libs.openid.appauth)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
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
