# Decisiones

Una línea por decisión. Lo que no está en el encargo y se resolvió con la opción más simple.

- **Pantallas del público en `:nucleo`** (`nucleo/.../pantallas/`), no en `:app`: el Creador debe mostrar en «Ver como» exactamente lo que ve el público, y una app no puede usar las pantallas de otra. `:app` queda con el arranque, el ícono y la tarea semanal. Lo de administración vive solo en `:creador`.
- **Los mapas del APK se copian de `data/v1/` al compilar** (tarea `copiaDatos`): antes había dos copias en el repositorio.
- **Formato con Spotless y ktfmt** (estilo de Kotlin, 120 caracteres): reescribe siempre igual, sin ajustes a mano.
