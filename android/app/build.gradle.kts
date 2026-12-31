plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val catBrainUrl = providers.gradleProperty("CAT_BRAIN_URL").orElse("https://cat-phone-assistant-oundo-nelsons-projects.vercel.app/api/chat").get()
val escapedCatBrainUrl = catBrainUrl.replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.catcpn.catphone"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.catcpn.catphone"
        minSdk = 26
        targetSdk = 35
        versionCode = 3
        versionName = "1.2.0"
        buildConfigField("String", "CAT_BRAIN_URL", "\"$escapedCatBrainUrl\"")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}
dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.core:core-ktx:1.15.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
