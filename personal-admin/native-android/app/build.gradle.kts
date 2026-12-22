plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.thearkspa.owner"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.thearkspa.owner"
        minSdk = 26
        targetSdk = 35
        versionCode = 10
        versionName = "0.9.1"
    }
    signingConfigs {
        create("release") {
            val path = System.getenv("ANDROID_KEYSTORE_PATH")
            val aliasValue = System.getenv("ANDROID_RELEASE_KEY_ALIAS")
            val keyPasswordValue = System.getenv("ANDROID_RELEASE_KEY_PASSWORD")
            val storePasswordValue = System.getenv("ANDROID_RELEASE_STORE_PASSWORD")
            if (!path.isNullOrBlank() && !aliasValue.isNullOrBlank() && !keyPasswordValue.isNullOrBlank() && !storePasswordValue.isNullOrBlank()) {
                storeFile = file(path)
                keyAlias = aliasValue
                keyPassword = keyPasswordValue
                storePassword = storePasswordValue
            }
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug { applicationIdSuffix = ".test"; versionNameSuffix = "-test" }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true; buildConfig = true }
    packaging { jniLibs { useLegacyPackaging = true } }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.activity:activity-compose:1.10.0")
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment-ktx:1.8.5")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
