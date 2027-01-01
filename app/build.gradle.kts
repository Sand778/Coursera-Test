import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

fun props(nombre: String) = Properties().apply { rootProject.file(nombre).takeIf { it.exists() }?.inputStream()?.use { load(it) } }
val firmaReal = props("keystore.properties")         // firma de producción (opcional, nunca se sube)

android {
    namespace = "com.rutamall.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.rutamall.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "1.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        androidResources { localeFilters += listOf("es", "en") }
    }

    signingConfigs {
        // Clave de desarrollo compartida: permite instalar una versión encima de otra sin desinstalar.
        create("desarrollo") {
            storeFile = rootProject.file("firma/desarrollo.keystore"); storePassword = "android"; keyAlias = "androiddebugkey"; keyPassword = "android"
        }
        if (firmaReal.isNotEmpty()) create("produccion") {
            storeFile = rootProject.file(firmaReal.getProperty("archivo")); storePassword = firmaReal.getProperty("clave")
            keyAlias = firmaReal.getProperty("alias"); keyPassword = firmaReal.getProperty("claveAlias") ?: firmaReal.getProperty("clave")
        }
    }
    buildTypes {
        debug { signingConfig = signingConfigs.getByName("desarrollo"); applicationIdSuffix = ".pruebas" }
        release {
            isMinifyEnabled = true; isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.findByName("produccion") ?: signingConfigs.getByName("desarrollo")
            // Teléfonos reales: ARM de 64 y 32 bits
            ndk { abiFilters += (findProperty("abis") as String?)?.split(",") ?: listOf("arm64-v8a", "armeabi-v7a") }
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true }
    packaging { resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/*.version", "DebugProbesKt.bin") }
    testOptions { unitTests { isIncludeAndroidResources = true; all { it.maxHeapSize = "2g"; it.maxParallelForks = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 3); it.systemProperty("robolectric.pixelCopyRenderMode", "hardware") } } }
    lint { abortOnError = true; checkReleaseBuilds = false; warningsAsErrors = false }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

dependencies {
    implementation(project(":nucleo"))
    implementation("androidx.core:core-splashscreen:1.0.1")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.51.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.51.0")
}
