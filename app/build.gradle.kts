plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

fun prop(name: String): String =
    (project.findProperty(name) as String?) ?: System.getenv(name) ?: ""

android {
    namespace = "com.deepshare.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.deepshare.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        buildConfigField("String", "EUDV_ENDPOINT", "\"${prop("EUDV_ENDPOINT")}\"")
        buildConfigField("String", "EUDV_REGION", "\"${prop("EUDV_REGION")}\"")
        buildConfigField("String", "EUDV_VIDEO_BUCKET", "\"${prop("EUDV_VIDEO_BUCKET")}\"")
        buildConfigField("String", "EUDV_VIDEO_ACCESS_KEY", "\"${prop("EUDV_VIDEO_ACCESS_KEY")}\"")
        buildConfigField("String", "EUDV_VIDEO_SECRET", "\"${prop("EUDV_VIDEO_SECRET")}\"")
        buildConfigField("String", "EUDV_IMAGE_BUCKET", "\"${prop("EUDV_IMAGE_BUCKET")}\"")
        buildConfigField("String", "EUDV_IMAGE_ACCESS_KEY", "\"${prop("EUDV_IMAGE_ACCESS_KEY")}\"")
        buildConfigField("String", "EUDV_IMAGE_SECRET", "\"${prop("EUDV_IMAGE_SECRET")}\"")
        buildConfigField("String", "STRIPE_PK", "\"${prop("STRIPE_PK")}\"")
        buildConfigField("String", "STRIPE_SK", "\"${prop("STRIPE_SK")}\"")
    }

    buildTypes {
        release {
            isMinifyEnabled = false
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
    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("androidx.core:core-ktx:1.13.1")

    // Networking
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // org.json sudah built-in di Android
    // Media playback
    implementation("androidx.media3:media3-exoplayer:1.4.0")
    implementation("androidx.media3:media3-ui:1.4.0")
    // Image loading
    implementation("io.coil-kt:coil-compose:2.6.0")
    // Stripe
    implementation("com.stripe:stripe-android:20.48.0")
    // Ads
    implementation("com.google.android.gms:play-services-ads:23.2.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
