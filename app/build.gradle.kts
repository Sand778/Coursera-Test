plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

// la firma y los tipos de compilación están en el build.gradle.kts de la raíz, iguales para las dos apps
extra["nombreApk"] = "RutaMall"

android {
    namespace = "com.rutamall.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.rutamall.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "2.0.0"
        androidResources { localeFilters += listOf("es", "en") }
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
