buildscript {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    dependencies {
        // AGP 9 trae Kotlin integrado, pero SceneView 4.72 exige Kotlin >= 2.3.
        // Se fuerza la version de KGP declarandola en el classpath (ver docs de AGP 9).
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    id("com.android.application") version "9.4.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}
