buildscript {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    dependencies {
        // R157：云端影视源需要直接执行 TVBox Python Spider 脚本，接入 Chaquopy 运行时
        classpath("com.chaquo.python:gradle:17.2.0")
    }
}

plugins {
    id("com.android.application") version "8.13.2" apply false
    id("com.android.library") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.4.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("com.google.devtools.ksp") version "2.3.12" apply false
    id("com.android.compose.screenshot") version "0.0.1-alpha16" apply false
    id("org.jetbrains.kotlin.kapt") version "2.4.21" apply false
}
