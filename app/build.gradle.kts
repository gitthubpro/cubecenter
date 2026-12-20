import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}


// Sabit debug anahtari (base64): derleme sirasinda dosyaya yazilir.
val debugKeystoreFile = file("debug.keystore")
run { // Her derlemede ayni sabit anahtar: dosya varsa da uzerine yazilir
    debugKeystoreFile.writeBytes(
        Base64.getDecoder().decode(
            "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"
        )
    )
}

android {
    namespace = "com.cubecenter.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.cubecenter.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"
    }

    signingConfigs {
        getByName("debug") {
            // Sabit imza: her derlemede ayni anahtar kullanilir,
            // uygulama silinmeden guncellenebilir.
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
            storeType = "PKCS12"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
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
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
}
