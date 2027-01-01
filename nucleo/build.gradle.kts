import java.util.Properties

plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

// URL y clave pública de Supabase (opcional, ver docs/SERVIDOR.md). Nunca la clave service_role.
val servidor =
    Properties().apply {
        rootProject.file("servidor.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
    }

fun valor(clave: String, entorno: String) = servidor.getProperty(clave) ?: System.getenv(entorno) ?: ""

/** El APK incluye una copia de los mismos archivos que se publican en `data/v1/`. */
abstract class CopiaDatos : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.NAME_ONLY) abstract val origen: ConfigurableFileCollection

    @get:OutputDirectory abstract val salida: DirectoryProperty

    @TaskAction
    fun copiar() {
        val destino = salida.get().dir("datos").asFile
        destino.deleteRecursively()
        destino.mkdirs()
        origen.forEach { it.copyTo(destino.resolve(it.name)) }
    }
}

val copiaDatos =
    tasks.register<CopiaDatos>("copiaDatos") { origen.from(rootProject.fileTree("data/v1") { include("*.json") }) }

android {
    namespace = "com.rutamall.nucleo"
    compileSdk = 36

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
        val rama = valor("ramaDatos", "RAMA_DATOS").ifEmpty { "master" }
        val datos = "https://raw.githubusercontent.com/Sand778/Coursera-Test/$rama/data/v1/"
        buildConfigField("String", "SERVIDOR_URL", "\"${valor("url", "SUPABASE_URL")}\"")
        buildConfigField("String", "SERVIDOR_CLAVE", "\"${valor("anonKey", "SUPABASE_ANON_KEY")}\"")
        buildConfigField("String", "DATOS_URL", "\"$datos\"")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all { it.maxHeapSize = "2g" }
        }
    }
    lint { abortOnError = true }
}

androidComponents {
    onVariants { it.sources.assets?.addGeneratedSourceDirectory(copiaDatos, CopiaDatos::salida) }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    val compose = platform("androidx.compose:compose-bom:2025.11.01")
    api(compose)
    api("androidx.compose.ui:ui")
    api("androidx.compose.foundation:foundation")
    api("androidx.compose.material3:material3")
    api("androidx.compose.material:material-icons-extended")
    api("androidx.core:core-ktx:1.17.0")
    api("androidx.activity:activity-compose:1.11.0")
    api("androidx.navigation:navigation-compose:2.9.6")
    api("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    api("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    api("androidx.room:room-ktx:2.8.4")
    ksp("androidx.room:room-compiler:2.8.4")
    api("androidx.work:work-runtime-ktx:2.11.0")
    api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("androidx.browser:browser:1.9.0")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    implementation("com.google.mlkit:text-recognition:16.0.1") // lee la factura dentro del teléfono, sin internet
    api("com.google.zxing:core:3.5.3") // códigos QR

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
}
