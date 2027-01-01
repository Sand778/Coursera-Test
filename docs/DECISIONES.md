# Decisiones

Una línea por decisión. Lo que no está en el encargo y se resolvió con la opción más simple.

- **Pantallas del público en `:nucleo`** (`nucleo/.../pantallas/`), no en `:app`: el Creador debe mostrar en «Ver como» exactamente lo que ve el público, y una app no puede usar las pantallas de otra. `:app` queda con el arranque, el ícono y la tarea semanal. Lo de administración vive solo en `:creador`.
- **Los mapas del APK se copian de `data/v1/` al compilar** (tarea `copiaDatos`): antes había dos copias en el repositorio.
- **Formato con Spotless y ktfmt** (estilo de Kotlin, 120 caracteres): reescribe siempre igual, sin ajustes a mano.
- **Cupón de fin de año:** los puntos que valen $1 dan 1 %. Así el porcentaje y el tope en dólares siempre coinciden: 5 % descuenta $5 como máximo.
- **Los cupones que ya existían en un teléfono también quedan con tope** al actualizar. Solo hay instalaciones de prueba.
- **Cada factura guarda los puntos que dará** al registrarse. Si la regla cambia mientras espera revisión, se respeta lo que se le mostró a la persona.
- **Un cupón pide el total de la compra** en caja, porque sin él no se puede calcular el tope. El código de puntos no lo exige: si falta, se reconoce a la tienda el valor completo.
- **`config_version` empieza con los valores de `data/v1/config.json`;** una prueba compara las dos copias.
- **La app 1.1.0 y la de prueba usan la misma llave pública.** Pasar a la de producción exige desinstalar; se explica en `RUTAMALL.md`.
- **La configuración se busca cada vez que se abre la app** (es un archivo de 1 KB), no una vez por semana como los mapas. Así lo publicado llega el mismo día.
- **Con una configuración buena del servidor no se retrocede al archivo** si el servidor falla: el archivo puede ser más viejo.
- **`url_base` se agregó a la configuración** (vacío). Lo necesitan los QR cuando haya dominio.
- **`textos` reemplaza cualquier texto de la app** usando su nombre en `strings.xml`.
- **Con una función apagada, el servidor también rechaza sus llamadas;** el equipo puede usarla si está encendida en `pruebas`.
- **Los formularios van dentro de la pantalla,** no en cuadros flotantes: con letra grande y el teclado abierto, un cuadro flotante no deja ver lo que se escribe. «Mi auto» es una pantalla por lo mismo.
- **Se lee un QR tomando una foto** con la cámara del teléfono, no con video dentro de la app: no pide permiso de cámara ni agrega peso.
- **«Mis facturas» es una pantalla propia** dentro de Mi cuenta, y «Registrar compra» ya no aparece al llegar a un local: queda en Mis puntos y en la ficha, como pide el encargo.
- **El recorrido de muestra salió de la ruta pública** y pasa a Pruebas, en el Creador.
- **En un teléfono en inglés, las pantallas que no están traducidas salen en español.** Los nombres de pisos y pasillos no se traducen, porque así están en los letreros.
- **Las versiones viejas con ejemplos encendidos se limpian solas** al abrir la app nueva.
- **Una oferta que empieza hoy aparece al momento;** las vencidas se retiran cada minuto.
