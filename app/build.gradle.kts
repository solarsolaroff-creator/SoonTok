import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val tikwmApiKey = (localProps.getProperty("TIKWM_API_KEY") ?: System.getenv("TIKWM_API_KEY") ?: "").trim()
val soontokBackendUrl = (localProps.getProperty("SOONTOK_BACKEND_URL") ?: localProps.getProperty("REPTOK_BACKEND_URL") ?: System.getenv("SOONTOK_BACKEND_URL") ?: System.getenv("REPTOK_BACKEND_URL") ?: "http://127.0.0.1:8080").trim().removeSuffix("/")
val soontokApiKey = (localProps.getProperty("SOONTOK_API_KEY") ?: localProps.getProperty("REPTOK_API_KEY") ?: System.getenv("SOONTOK_API_KEY") ?: System.getenv("REPTOK_API_KEY") ?: "").trim()
val pocketbaseUrl = (localProps.getProperty("POCKETBASE_URL") ?: System.getenv("POCKETBASE_URL") ?: "http://127.0.0.1:8090").trim().removeSuffix("/")
val rapidApiKey = (localProps.getProperty("RAPIDAPI_KEY") ?: System.getenv("RAPIDAPI_KEY") ?: "").trim()
val rapidApiHost = (localProps.getProperty("RAPIDAPI_HOST") ?: System.getenv("RAPIDAPI_HOST") ?: "").trim()
val firebaseProjectId = (localProps.getProperty("FIREBASE_PROJECT_ID") ?: System.getenv("FIREBASE_PROJECT_ID") ?: "").trim()
val firebaseWebApiKey = (localProps.getProperty("FIREBASE_WEB_API_KEY") ?: System.getenv("FIREBASE_WEB_API_KEY") ?: "").trim()
val firebaseStorageBucket = (localProps.getProperty("FIREBASE_STORAGE_BUCKET") ?: System.getenv("FIREBASE_STORAGE_BUCKET") ?: (if (firebaseProjectId.isNotBlank()) "$firebaseProjectId.appspot.com" else "")).trim()
val tiktokClientKey = (localProps.getProperty("TIKTOK_CLIENT_KEY") ?: System.getenv("TIKTOK_CLIENT_KEY") ?: "").trim()
val tiktokRedirectUri = (localProps.getProperty("TIKTOK_REDIRECT_URI") ?: System.getenv("TIKTOK_REDIRECT_URI") ?: "").trim()

android {
    namespace = "com.example.soontok"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.soontok"
        minSdk = 26
        targetSdk = 34
        versionCode = (System.getenv("VERSION_CODE") ?: localProps.getProperty("VERSION_CODE") ?: "1").toInt()
        versionName = (System.getenv("VERSION_NAME") ?: localProps.getProperty("VERSION_NAME") ?: "1.0.0")

        buildConfigField("String", "TIKWM_API_KEY", "\"${tikwmApiKey}\"")
        buildConfigField("String", "SOONTOK_BACKEND_URL", "\"${soontokBackendUrl}\"")
        buildConfigField("String", "SOONTOK_API_KEY", "\"${soontokApiKey}\"")
        buildConfigField("String", "POCKETBASE_URL", "\"${pocketbaseUrl}\"")
        buildConfigField("String", "RAPIDAPI_KEY", "\"${rapidApiKey}\"")
        buildConfigField("String", "RAPIDAPI_HOST", "\"${rapidApiHost}\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"${firebaseProjectId}\"")
        buildConfigField("String", "FIREBASE_WEB_API_KEY", "\"${firebaseWebApiKey}\"")
        buildConfigField("String", "FIREBASE_STORAGE_BUCKET", "\"${firebaseStorageBucket}\"")
        buildConfigField("String", "TIKTOK_CLIENT_KEY", "\"${tiktokClientKey}\"")
        buildConfigField("String", "TIKTOK_REDIRECT_URI", "\"${tiktokRedirectUri}\"")

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.3")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.navigation:navigation-compose:2.7.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.media3:media3-exoplayer:1.3.1")
    implementation("androidx.media3:media3-ui:1.3.1")
    implementation("androidx.webkit:webkit:1.8.0")

    implementation("io.coil-kt:coil-compose:2.6.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
