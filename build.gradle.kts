// Библиотека ИИ (LiteRT-LM) собрана новым Kotlin/Java 25, а штатный D8 из Android Gradle Plugin 8.7
// такие классы не читает («Unsupported class file major version 69»). Подключаем свежий R8/D8.
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath("com.android.tools:r8:9.1.29")
    }
}

plugins {
    id("com.android.application") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20" apply false
    id("com.google.devtools.ksp") version "2.0.20-1.0.25" apply false
}
