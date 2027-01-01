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

// Formato único: `./gradlew spotlessApply` lo aplica y `./gradlew revisarFormato` lo exige en el CI.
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
