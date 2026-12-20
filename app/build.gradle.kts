plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.scgo.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.scgo.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 9
        versionName = "0.8.0"
        // MediaPipe-модели работают на 64-битных ARM; так APK заметно меньше
        ndk { abiFilters += "arm64-v8a" }
    }

    // Постоянный ключ SCGO: подпись одинаковая во всех сборках, поэтому новая версия
    // ставится поверх старой, а Android не считает APK «чужим» (debug-ключ на сервере
    // GitHub каждый раз новый).
    signingConfigs {
        create("scgo") {
            storeFile = file("scgo-release.jks")
            storePassword = "scgo-store-2026"
            keyAlias = "scgo"
            keyPassword = "scgo-store-2026"
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        debug { signingConfig = signingConfigs.getByName("scgo") }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("scgo")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // LiteRT-LM собран более новым Kotlin, чем в проекте: пропускаем проверку версии метаданных
    kotlinOptions { jvmTarget = "17"; freeCompilerArgs += "-Xskip-metadata-version-check" }
    buildFeatures { compose = true; buildConfig = true }
    lint { abortOnError = false; checkReleaseBuilds = false }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.2")
    // Биометрия: BiometricPrompt требует FragmentActivity; свежий fragment — для совместимости с activity 1.9
    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.fragment:fragment:1.8.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.glance:glance-appwidget:1.1.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // Локальный ИИ: рантайм LiteRT-LM (модели .litertlm, в том числе с фото)
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.20.0")
    implementation("com.google.guava:guava:33.3.1-android")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
