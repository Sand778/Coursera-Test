import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import com.android.build.api.variant.impl.VariantOutputImpl
import java.util.Properties

plugins {
    id("com.android.application") version "8.13.2" apply false
    id("com.android.library") version "8.13.2" apply false
    id("org.jetbrains.kotlin.android") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.2.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.2.21" apply false
    id("com.google.devtools.ksp") version "2.2.21-2.0.4" apply false
    id("io.github.takahirom.roborazzi") version "1.51.0" apply false
    id("com.diffplug.spotless") version "8.12.0"
}

// ─────────────────────────── firma de las dos apps ───────────────────────────
// La llave de producción vive en keystore.properties, que nunca se sube. Sin ella, `release` solo compila si se pide
// de forma explícita con -PfirmaDePrueba: la llave de prueba es pública y cualquiera podría firmar una actualización.
val archivoFirma = rootProject.file("keystore.properties")
val firma = Properties().apply { if (archivoFirma.exists()) archivoFirma.inputStream().use { load(it) } }
val firmaDePrueba = providers.gradleProperty("firmaDePrueba").isPresent

val problemaDeFirma: String? = run {
    val faltan = listOf("storeFile", "storePassword", "keyAlias", "keyPassword").filter { firma.getProperty(it).isNullOrBlank() }
    when {
        !archivoFirma.exists() ->
            "Falta keystore.properties con tu llave de producción. " +
                "Para un APK de prueba agrega -PfirmaDePrueba (ver RUTAMALL.md)."
        faltan.isNotEmpty() -> "A keystore.properties le falta: ${faltan.joinToString()} (ver RUTAMALL.md)."
        !rootProject.file(firma.getProperty("storeFile")).exists() ->
            "No existe la llave ${firma.getProperty("storeFile")} que indica keystore.properties."
        else -> null
    }
}

subprojects {
    plugins.withId("com.android.application") {
        extensions.configure<ApplicationExtension> {
            signingConfigs {
                create("desarrollo") {
                    storeFile = rootProject.file("firma/desarrollo.keystore")
                    storePassword = "android"
                    keyAlias = "androiddebugkey"
                    keyPassword = "android"
                }
                if (problemaDeFirma == null)
                    create("produccion") {
                        storeFile = rootProject.file(firma.getProperty("storeFile"))
                        storePassword = firma.getProperty("storePassword")
                        keyAlias = firma.getProperty("keyAlias")
                        keyPassword = firma.getProperty("keyPassword")
                    }
            }
            buildTypes {
                getByName("debug") {
                    signingConfig = signingConfigs.getByName("desarrollo")
                    applicationIdSuffix = ".pruebas"
                }
                getByName("release") {
                    isMinifyEnabled = true
                    isShrinkResources = true
                    proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
                    signingConfig = signingConfigs.findByName(if (firmaDePrueba) "desarrollo" else "produccion")
                    // teléfonos reales: ARM de 64 y 32 bits
                    ndk {
                        abiFilters += (findProperty("abis") as String?)?.split(",") ?: listOf("arm64-v8a", "armeabi-v7a")
                    }
                }
            }
        }
        extensions.configure<ApplicationAndroidComponentsExtension> {
            onVariants { v ->
                val fin = if (v.buildType == "release" && !firmaDePrueba) "" else "-prueba"
                v.outputs.forEach { s ->
                    (s as VariantOutputImpl).outputFileName.set(
                        s.versionName.map { "${project.extra["nombreApk"]}-$it$fin.apk" }
                    )
                }
            }
        }
        // se avisa antes de compilar, no al final
        gradle.taskGraph.whenReady {
            val publica = listOf("packageRelease", "packageReleaseBundle").any { hasTask("${project.path}:$it") }
            if (publica && !firmaDePrueba && problemaDeFirma != null) throw GradleException(problemaDeFirma)
        }
    }
}

// ─────────────────────────── formato ───────────────────────────
// `./gradlew spotlessApply` lo aplica y `./gradlew revisarFormato` lo exige en el CI.
spotless {
    kotlin {
        target("*/src/**/*.kt")
        ktfmt("0.64").kotlinlangStyle().configure { it.setMaxWidth(120) }
    }
}

/** ktfmt no parte los textos largos: esta tarea avisa si una línea pasa de 120 caracteres. */
abstract class LineasLargas : DefaultTask() {
    @get:InputFiles @get:PathSensitive(PathSensitivity.RELATIVE) abstract val codigo: ConfigurableFileCollection

    @TaskAction
    fun revisar() {
        val largas =
            codigo.flatMap { f ->
                f.readLines().mapIndexedNotNull { i, l -> if (l.length > 120) "${f.path}:${i + 1}" else null }
            }
        if (largas.isNotEmpty()) throw GradleException("Líneas de más de 120 caracteres:\n" + largas.joinToString("\n"))
    }
}

val lineasLargas =
    tasks.register<LineasLargas>("lineasLargas") { codigo.from(fileTree(rootDir) { include("*/src/**/*.kt") }) }

tasks.register("revisarFormato") { dependsOn("spotlessCheck", lineasLargas) }
