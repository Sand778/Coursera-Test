# Pendientes

Lo que no se puede hacer todavía, quién lo da y dónde se agrega cuando llegue.

| Qué falta | Quién lo da | Dónde se agrega |
|---|---|---|
| Planos oficiales y directorios internos de los malls | Cada mall | `tools/fuentes/` y `tools/plano_albrook.py` como ejemplo |
| Fotos, logos, menús, ofertas y contactos de los locales | Cada local | La app, en Mi cuenta → Tengo un local. El Creador los aprueba en Hoy |
| Posiciones exactas de 638 locales aproximados | Los dueños, con el modo recorrido | Creador → Malls → Recorrido, y luego Exportar cambios |
| Proyecto de Supabase y sus claves | Los dueños | `servidor.properties`, según `docs/SERVIDOR.md` |
| Acceso con Google y Facebook | Los dueños | Supabase → Authentication → Providers |
| Cobro en línea con Yappy o tarjeta | Los dueños | Por ahora, registro manual en Creador → Comercial → Cobros |
| Avisos instantáneos con Firebase | Los dueños | Hoy los avisos salen con WorkManager, sin Firebase |
| Dominio propio y publicación de la web | Los dueños | Carpeta `web/` y la dirección en la configuración (`url_base`) |
| Llave de firma de producción y publicación en Google Play | Los dueños | `keystore.properties`, según `RUTAMALL.md` |
| App nativa de iPhone | Más adelante | La web cubre mientras tanto |
| Consulta de facturas a la DGI | Por investigar | `LectorFactura` y `registrar_factura` |
| Textos legales definitivos, contratos y registro de la marca | Un abogado | `docs/PRIVACIDAD.md` es solo un borrador |
