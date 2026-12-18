import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// The Firebase client file is git-ignored (public repo); without it the app still builds and push stays hidden.
if (file("google-services.json").exists()) {
    apply(plugin = libs.plugins.google.services.get().pluginId)
}

val prodApiBaseUrl = "https://sti-ormoc-smart-library.vercel.app/"

// local.properties is git-ignored; its optional api.baseUrl feeds debug builds only (D-08, D-09).
// Read and validated lazily, when the debug BuildConfig is generated, so a bad value never breaks release.
val debugCleartextHosts = setOf("10.0.2.2", "localhost", "127.0.0.1") // keep in step with src/debug network_security_config.xml

fun debugApiBaseUrl(): String {
    val localProps = Properties().apply {
        providers.fileContents(rootProject.layout.projectDirectory.file("local.properties"))
            .asText.orNull?.let { load(it.reader()) }
    }
    val url = (localProps.getProperty("api.baseUrl") ?: "").trim().ifEmpty { prodApiBaseUrl }
    // The value is pasted into generated Java: a quote, backslash or newline would break or inject code.
    require(url.none { it.isISOControl() || it == '"' || it == '\\' }) {
        "api.baseUrl must not contain quotes, backslashes or control characters"
    }
    val uri = runCatching { URI(url) }.getOrNull()
    val scheme = uri?.scheme
    val host = uri?.host
    require(host != null && (scheme == "https" || (scheme == "http" && host in debugCleartextHosts))) {
        "api.baseUrl must be https://..., or http:// for ${debugCleartextHosts.joinToString()} only (the debug network config blocks other cleartext hosts)"
    }
    return url
}

android {
    namespace = "com.example.stismartlib"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.example.stismartlib"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Only a debug build run with -Ppush.debugAvailable=true turns this on (see androidComponents below).
        buildConfigField("boolean", "PUSH_DEBUG_AVAILABLE", "false")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            buildConfigField("String", "API_BASE_URL", "\"$prodApiBaseUrl\"")
            buildConfigField("boolean", "PUSH_DEBUG_AVAILABLE", "false")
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

androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        variant.buildConfigFields?.put(
            "API_BASE_URL",
            providers.provider { com.android.build.api.variant.BuildConfigField("String", "\"${debugApiBaseUrl()}\"", null) },
        )
        variant.buildConfigFields?.put(
            "PUSH_DEBUG_AVAILABLE",
            providers.gradleProperty("push.debugAvailable").map {
                com.android.build.api.variant.BuildConfigField("boolean", (it == "true").toString(), null)
            }.orElse(com.android.build.api.variant.BuildConfigField("boolean", "false", null)),
        )
    }
    // Release unit tests are off by default in AGP 9; ApiConfigTest must prove release is production (D-09).
    beforeVariants(selector().withBuildType("release")) { variant ->
        variant.hostTests[com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE]?.enable = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.livedata.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.activity.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.runtime.saveable)
    implementation(libs.androidx.navigation.compose)
    implementation("androidx.compose.material:material-icons-extended")
    implementation(libs.compose.icons.lucide)
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.browser)
    implementation(libs.coil.compose)
    implementation(libs.coil.svg)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.messaging)
    // firebase-messaging only brings it at runtime scope; GoogleApiAvailability needs it to compile.
    implementation(libs.play.services.base)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.mockwebserver)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
