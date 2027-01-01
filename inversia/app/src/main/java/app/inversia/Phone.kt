package app.inversia

import android.app.KeyguardManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Debug
import android.provider.Settings
import java.io.File
import java.security.MessageDigest
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Lo que se puede saber de la seguridad del teléfono. Son señales, no pruebas: un atacante experto puede ocultarlas. */
data class PhoneStatus(
    val hasLock: Boolean,
    /** La app está firmada con la llave original: nadie la modificó y la volvió a empaquetar. */
    val genuine: Boolean,
    val rooted: Boolean,
    val beingInspected: Boolean,
    val usbDebugging: Boolean,
    val patchDate: LocalDate?,
    val hardwareKeys: Boolean,
) {
    fun isPatchOld(today: LocalDate = LocalDate.now()): Boolean = patchDate != null && patchDate.isBefore(today.minusMonths(12))

    /** Motivo para no mover dinero real en este teléfono; null si no hay ninguno. */
    val danger: String?
        get() = when {
            !genuine -> "Esta copia de InversIA no es la original. Por seguridad no opera con dinero real: desinstálala y usa la APK que recibiste."
            rooted -> "Este teléfono está modificado (root) y otras apps podrían leer tus claves. Por seguridad no se opera con dinero real."
            beingInspected -> "Otro programa está inspeccionando la app. Por seguridad no se opera con dinero real."
            !hasLock -> "Activa un bloqueo de pantalla (PIN, patrón o huella) en los ajustes del teléfono para operar con dinero real."
            else -> null
        }
}

object Phone {
    /** SHA-256 del certificado con el que se firma la APK. Quien compile con su propia llave debe cambiarlo. */
    const val CERTIFICATE = "ff4ef2546fde377b58403eb6b85bdbfd242ebe6c3983dca75a0e865acbe5f9ab"

    private val SU_PATHS = listOf(
        "/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su", "/vendor/bin/su", "/system/sd/xbin/su",
        "/data/local/su", "/data/local/bin/su", "/data/local/xbin/su", "/data/adb/magisk", "/system/app/Superuser.apk",
    )

    fun status(context: Context, hardwareKeys: Boolean): PhoneStatus = PhoneStatus(
        hasLock = context.getSystemService(KeyguardManager::class.java).isDeviceSecure,
        // La versión de pruebas se firma con otra llave a propósito.
        genuine = BuildConfig.DEBUG || certificates(context) == listOf(CERTIFICATE),
        rooted = Build.TAGS?.contains("test-keys") == true || SU_PATHS.any { File(it).exists() },
        beingInspected = !BuildConfig.DEBUG &&
            (Debug.isDebuggerConnected() || context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0),
        usbDebugging = Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1,
        patchDate = try {
            LocalDate.parse(Build.VERSION.SECURITY_PATCH)
        } catch (_: DateTimeParseException) {
            null
        },
        hardwareKeys = hardwareKeys,
    )

    private fun certificates(context: Context): List<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
            info?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        }
        return signatures.orEmpty().map { s ->
            MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
        }
    }
}
