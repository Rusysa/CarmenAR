import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

/**
 * Clave de OpenRouter para la fase de pruebas. Se lee de local.properties (ignorado por git)
 * o de la variable de entorno OPENROUTER_API_KEY, para que nunca quede en el repositorio.
 * Ojo: al ir dentro del APK, cualquiera con el APK puede extraerla.
 */
val openRouterApiKey: String = run {
    val local = Properties()
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(local::load)
    local.getProperty("OPENROUTER_API_KEY") ?: System.getenv("OPENROUTER_API_KEY") ?: ""
}

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "mx.unacar.carmenaar"
    compileSdk = 37

    defaultConfig {
        applicationId = "mx.unacar.carmenaar"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"
        buildConfigField("String", "OPENROUTER_API_KEY", "\"${openRouterApiKey.trim()}\"")

        ndk {
            // arm64 para dispositivos reales, x86_64 para el emulador de desarrollo.
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Solo arm64 en release: mantiene el APK por debajo del objetivo de tamano.
            ndk {
                abiFilters.clear()
                abiFilters += "arm64-v8a"
            }
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
            )
        }
    }

    lint {
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_21)
    }
}

/**
 * El filtro `ndk.abiFilters` del buildType no elimina las librerias nativas que
 * aportan los AAR (Filament, gltfio, ARCore), por lo que se excluyen aqui para
 * el APK de release: solo ARM64 en produccion, x86_64 se conserva en debug.
 */
androidComponents {
    onVariants { variant ->
        if (variant.buildType == "release") {
            variant.packaging.jniLibs.excludes.add("lib/x86_64/**")
        }
    }
}

dependencies {
    // BOM 2026.11 exige compileSdk 37.1 (no instalado); 2026.09 compila contra 37.0.
    implementation(platform("androidx.compose:compose-bom:2026.09.00"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    // ARCore + Filament + SceneView (render procedural, sin modelos glTF)
    implementation("io.github.sceneview:arsceneview:4.72.0")

    testImplementation("junit:junit:4.13.2")
    // org.json real para probar el parser en la JVM (Android ya lo incluye en runtime).
    testImplementation("org.json:json:20240303")
}
