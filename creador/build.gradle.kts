plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
    id("io.github.takahirom.roborazzi")
}

// la firma y los tipos de compilación están en el build.gradle.kts de la raíz, iguales para las dos apps
extra["nombreApk"] = "RutaMall-Creador"

/**
 * Lo ya verificado en los malls, para no perderlo al exportar sin internet, y los textos de la app pública, para
 * encontrarlos por lo que dicen.
 */
abstract class CopiaParaElCreador : DefaultTask() {
    @get:InputFile @get:PathSensitive(PathSensitivity.NONE) abstract val correcciones: RegularFileProperty
    @get:InputFiles @get:PathSensitive(PathSensitivity.NAME_ONLY) abstract val textos: ConfigurableFileCollection
    @get:OutputDirectory abstract val salida: DirectoryProperty

    @TaskAction
    fun copiar() {
        correcciones.get().asFile.copyTo(salida.file("correcciones.json").get().asFile, overwrite = true)
        textos.forEach { it.copyTo(salida.file("textos/${it.name}").get().asFile, overwrite = true) }
    }
}

val copiaParaElCreador =
    tasks.register<CopiaParaElCreador>("copiaParaElCreador") {
        correcciones.set(rootProject.file("tools/fuentes/correcciones.json"))
        textos.from(listOf("strings", "textos_es").map { rootProject.file("nucleo/src/main/res/values/$it.xml") })
    }

android {
    namespace = "com.rutamall.creador"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.rutamall.creador"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"
        androidResources { localeFilters += listOf("es") }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    packaging { resources.excludes += setOf("META-INF/{AL2.0,LGPL2.1}", "META-INF/*.version", "DebugProbesKt.bin") }
    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "2g"
                it.maxParallelForks = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 3)
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
            }
        }
    }
    lint {
        abortOnError = true
        checkReleaseBuilds = false
    }
}

androidComponents {
    onVariants { it.sources.assets?.addGeneratedSourceDirectory(copiaParaElCreador, CopiaParaElCreador::salida) }
}

kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    implementation(project(":nucleo"))
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.biometric:biometric:1.1.0") // huella o PIN del teléfono
    ksp("androidx.room:room-compiler:2.8.4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.16")
    testImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.51.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.51.0")
}
