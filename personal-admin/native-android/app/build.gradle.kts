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
        versionCode = 8
        versionName = "0.8.2"
        manifestPlaceholders["appLabel"] = "ARK"
    }
    signingConfigs {
        create("release") {
            val keystorePath = System.getenv("ANDROID_KEYSTORE_PATH")
            val keyAliasValue = System.getenv("ANDROID_RELEASE_KEY_ALIAS")
            val keyPasswordValue = System.getenv("ANDROID_RELEASE_KEY_PASSWORD")
            val storePasswordValue = System.getenv("ANDROID_RELEASE_STORE_PASSWORD")
            if (!keystorePath.isNullOrBlank() && !keyAliasValue.isNullOrBlank() &&
                !keyPasswordValue.isNullOrBlank() && !storePasswordValue.isNullOrBlank()
            ) {
                storeFile = file(keystorePath)
                keyAlias = keyAliasValue
                keyPassword = keyPasswordValue
                storePassword = storePasswordValue
            }
        }
    }
    buildTypes {
        release {
            buildConfigField("String", "DATA_BRANCH", "\"main\"")
            isMinifyEnabled = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        debug {
            applicationIdSuffix = ".test"
            manifestPlaceholders["appLabel"] = "ARK Test"
            buildConfigField("String", "DATA_BRANCH", "\"owner-app/integrated-completion\"")
        }
        create("ownerTest") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".test"
            manifestPlaceholders["appLabel"] = "ARK Test"
            buildConfigField("String", "DATA_BRANCH", "\"owner-app/integrated-completion\"")
            signingConfig = signingConfigs.getByName("release")
            matchingFallbacks += listOf("debug")
        }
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
    implementation("io.coil-kt:coil-compose:2.7.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}
