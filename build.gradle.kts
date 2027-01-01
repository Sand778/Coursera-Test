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

// Formato único: `./gradlew spotlessApply` lo aplica y `spotlessCheck` lo exige en el CI.
spotless {
    kotlin {
        target("*/src/**/*.kt")
        ktfmt("0.64").kotlinlangStyle().configure { it.setMaxWidth(120) }
        custom("120 caracteres por línea") { texto ->
            val larga = texto.lines().indexOfFirst { it.length > 120 }
            check(larga < 0) { "la línea ${larga + 1} pasa de 120 caracteres: ${texto.lines()[larga].trim().take(60)}…" }
            texto
        }
    }
}
