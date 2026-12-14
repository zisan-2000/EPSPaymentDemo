import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val localProperties = Properties().apply {
    rootProject.file("local.properties")
        .inputStream().use { load(it) }
}

fun epsProperty(key: String): String {
    val value = localProperties.getProperty(key)
        ?: error("Missing EPS property: $key")

    return "\"" + value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"") + "\""
}

val callbackProperties = Properties().apply {
    rootProject.file("tools/eps-callback/callback.properties").inputStream().use { load(it) }
}
val callbackHost = callbackProperties.getProperty("EPS_CALLBACK_HOST")

require(callbackHost == "epspaymentdemo.web.app") {
    "Configure the correct Firebase HTTPS host in tools/eps-callback/callback.properties"
}

android {
    namespace = "com.example.epspaymentdemo"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.epspaymentdemo"
        minSdk = 24
        targetSdk = 37
        versionCode = System.getenv("APP_VERSION_CODE")?.toIntOrNull() ?: 1
        versionName = System.getenv("APP_VERSION_NAME") ?: "1.0"

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"
        manifestPlaceholders["epsCallbackHost"] = callbackHost
        buildConfigField("String", "EPS_CALLBACK_HOST", "\"$callbackHost\"")
        buildConfigField("String", "EPS_ENV", epsProperty("EPS_ENV"))
        buildConfigField("String", "EPS_BASE_URL", epsProperty("EPS_BASE_URL"))
        buildConfigField("String", "EPS_MERCHANT_ID", epsProperty("EPS_MERCHANT_ID"))
        buildConfigField("String", "EPS_STORE_ID", epsProperty("EPS_STORE_ID"))
        buildConfigField("String", "EPS_USERNAME", epsProperty("EPS_USERNAME"))
        buildConfigField("String", "EPS_PASSWORD", epsProperty("EPS_PASSWORD"))
        buildConfigField("String", "EPS_HASH_KEY", epsProperty("EPS_HASH_KEY"))
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf(
                    "androidx.**",
                    "kotlin.**",
                    "kotlinx.**"
                )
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

    // Existing Android & Compose Dependencies
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // Ktor Networking
    implementation(libs.ktor.client.core)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.ktor.client.content.negotiation)
    implementation(libs.ktor.serialization.kotlinx.json)

    // JSON Serialization
    implementation(libs.kotlinx.serialization.json)

    // Coroutines
    implementation(libs.kotlinx.coroutines.android)

    // ViewModel
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Chrome Custom Tabs
    implementation(libs.androidx.browser)

    // Testing
    testImplementation(libs.junit)

    androidTestImplementation(
        platform(libs.androidx.compose.bom)
    )

    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    implementation(libs.play.services.location)
    // Google Maps Compose
    implementation(libs.maplibre.android)

}
