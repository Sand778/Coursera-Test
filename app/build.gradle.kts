import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("io.github.takahirom.roborazzi")
}

fun props(nombre: String) = Properties().apply { rootProject.file(nombre).takeIf { it.exists() }?.inputStream()?.use { load(it) } }
val servidor = props("servidor.properties")          // URL y clave pública de Supabase (opcional, ver docs/SERVIDOR.md)
val firmaReal = props("keystore.properties")         // firma de producción (opcional, nunca se sube)
fun valor(p: Properties, clave: String, entorno: String) = p.getProperty(clave) ?: System.getenv(entorno) ?: ""

android {
    namespace = "com.rutamall.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.rutamall.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        androidResources { localeFilters += listOf("es", "en") }
        buildConfigField("String", "SERVIDOR_URL", "\"${valor(servidor, "url", "SUPABASE_URL")}\"")
        buildConfigField("String", "SERVIDOR_CLAVE", "\"${valor(servidor, "anonKey", "SUPABASE_ANON_KEY")}\"")
        buildConfigField("String", "DATOS_URL", "\"https://raw.githubusercontent.com/Sand778/Coursera-Test/${valor(servidor, "ramaDatos", "RAMA_DATOS").ifEmpty { "master" }}/data/v1/\"")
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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("produccion") ?: signingConfigs.getByName("desarrollo")
            // Teléfonos reales: ARM de 64 y 32 bits
            ndk { abiFilters += (findProperty("abis") as String?)?.split(",") ?: listOf("arm64-v8a", "armeabi-v7a") }
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { compose = true; buildConfig = true }
    packaging { resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/*.version", "DebugProbesKt.bin") }
    testOptions { unitTests { isIncludeAndroidResources = true; all { it.maxHeapSize = "2g"; it.maxParallelForks = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 3); it.systemProperty("robolectric.pixelCopyRenderMode", "hardware") } } }
    lint { abortOnError = true; checkReleaseBuilds = false; warningsAsErrors = false }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    val compose = platform("androidx.compose:compose-bom:2025.11.01")
    implementation(compose)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.navigation:navigation-compose:2.9.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.room:room-ktx:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")
    implementation("androidx.work:work-runtime-ktx:2.11.0")
    implementation("androidx.browser:browser:1.9.0")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")   // lee la factura dentro del teléfono, sin internet
    implementation("com.google.zxing:core:3.5.3")                 // códigos QR
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation(compose)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.51.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.51.0")
}
