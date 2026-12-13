# MineroBTC no usa reflexión ni serialización automática: las reglas por defecto bastan.
# Se conservan los nombres de las clases del núcleo para que el registro técnico sea legible.
-keepnames class com.minerobtc.android.core.** { *; }
