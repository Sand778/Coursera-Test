# Cómo publicar Estirpe en Steam y en Epic Games

Qué está hecho, qué tienes que hacer tú y en qué orden. Datos de las tiendas consultados el 29 de diciembre de 2026; confírmalos en los enlaces, porque cambian.

## 1. Lo que solo puedes hacer tú

Estos pasos piden tu identidad, tu banco o tu firma. Nadie los puede hacer por ti.

### Steam ([alta oficial](https://partner.steamgames.com/doc/gettingstarted/onboarding))

1. Crea la cuenta de socio en <https://partner.steamgames.com> y firma los acuerdos. Puedes entrar como particular, con tu nombre legal.
2. Completa los datos de banco, impuestos e identidad. El titular de la cuenta bancaria debe coincidir con el nombre del alta.
3. Paga la tasa de **100 USD por juego**. Recibirás el **App ID**.
4. Cuenta con estos plazos: **21 días** desde el pago hasta poder lanzar, al menos **2 semanas** con la página de «Próximamente» publicada y de **1 a 5 días** de revisión de Valve.

### Epic ([distribución](https://store.epicgames.com/en-US/distribution))

1. Crea tu organización en el Portal de desarrolladores y pasa la verificación legal, fiscal y bancaria.
2. Paga la tasa de **100 USD por juego**.
3. Rellena el cuestionario de edades IARC (gratuito).
4. Si el juego tiene logros en otra tienda de PC, Epic exige que también los tenga allí. Están preparados.

## 2. Conectar el juego con cada tienda

El juego funciona completo sin tienda. Para activar logros y compras reales hay que instalar un complemento, porque los SDK de Valve y Epic no se pueden redistribuir en este repositorio.

### Steam

1. Instala [GodotSteam](https://godotsteam.com) (versión GDExtension para Godot 4.4 o posterior) en `addons/`.
2. En `project.godot`, escribe tu App ID en `[steam] initialization/app_id`.
3. En Steamworks, crea los 32 logros de `store_kit/logros/logros.csv` con los mismos identificadores (`API_NAME`) y sus dos iconos.
4. Guardado en la nube (Auto-Cloud): raíz `WinAppDataRoaming`, carpeta `Estirpe/saves`, patrón `*.sav`.
5. Exporta, edita `store_kit/steam/app_build.vdf` con tus números y ejecuta `store_kit/steam/subir.sh`.

### Epic

1. Instala [EOSG](https://github.com/3ddelano/epic-online-services-godot) en `addons/` y copia `store_kit/epic/epic_adapter.gd` a `addons/estirpe_epic/`.
2. Rellena los datos `epic/…` de la sección `[estirpe]` de `project.godot`.
3. Crea los mismos logros y los cuatro artículos de la tienda.
4. Sube la versión con `store_kit/epic/subir.bat`.

> **El adaptador de Epic está escrito a partir de la documentación y nunca se ha ejecutado contra Epic.** Pruébalo en su entorno *Sandbox* antes de enviar nada.

## 3. Compras dentro del juego

Hay cuatro paquetes de moneda. En Steam, Valve exige que un **servidor tuyo** inicie y confirme cada compra ([documentación](https://partner.steamgames.com/doc/features/microtransactions/implementation)); está hecho en `server/`.

1. Pide en Steamworks una *Publisher Web API key* con permiso de microtransacciones.
2. En la máquina del servidor, copia `server/.env.example` como `server/.env` y pon ahí la clave. **No la subas al repositorio ni la envíes por chat.**
3. Arranca con `SANDBOX=1`: el circuito funciona entero y no cobra.
4. Pon la dirección `https://…` del servidor en `[estirpe] store/backend`.
5. Haz una compra de prueba, comprueba que llegan las monedas y solo entonces cambia a `SANDBOX=0`.

Los precios están en `server/prices.json` (12 monedas). Son una propuesta: decídelos tú. Para ver la tienda sin cobrar, abre el juego con `Estirpe.exe -- --tienda-prueba`.

## 4. Declaraciones obligatorias

### Contenido hecho con IA

Steam pregunta por el contenido creado con IA que llega al jugador: arte, sonido, textos y traducción ([encuesta](https://partner.steamgames.com/doc/gettingstarted/contentsurvey)). En este juego los modelos, la música, los textos y las imágenes de la tienda se hicieron con ayuda de IA, así que **hay que declararlo** como *Pre-Generated*. El juego no genera nada con IA mientras se juega (*Live-Generated*: no). Texto propuesto:

> The game's 3D models, music, sound effects, interface art, store images and texts (Spanish and English) were created through code written with the help of an AI assistant (Claude), under the direction of the developer. Some surface textures and the base human body come from public-domain (CC0) libraries. No AI-generated content is produced while the game is running.

### Edades

Responde con sinceridad: guerra y muertes sin sangre visible, asesinatos y enfermedades contados en texto, compras dentro del juego. No hay desnudos, apuestas con dinero real, chat ni contacto entre jugadores. La bolsa usa solo moneda del juego.

### Licencias

`docs/LICENCIAS.txt` tiene que ir siempre junto al `.exe`. Los iconos son CC BY 3.0: se pueden vender dentro del juego si se cita a sus autores, y ya están citados en ese archivo y en los créditos.

## 5. Material de la página

| Qué | Dónde |
|---|---|
| Imágenes de Steam y Epic, con las medidas en el nombre | `store_kit/arte/` |
| Capturas 1920×1080 | `store_kit/capturas/` |
| Textos en español e inglés, etiquetas y requisitos | `store_kit/TEXTOS.md` |
| Logros e iconos | `store_kit/logros/` |

Falta un **tráiler**. No es obligatorio para la revisión de la página, pero ayuda mucho a vender: graba un par de minutos de juego real.

## 6. Antes de pulsar «Enviar a revisión»

- [ ] Jugar al menos una hora en un PC con Windows y tarjeta gráfica real.
- [ ] Probar en un PC con una GTX 1050 Ti y 16 GB de RAM, con la calidad «Alta», y corregir los requisitos de `TEXTOS.md` si hace falta.
- [ ] Escuchar la música y los efectos con altavoces.
- [ ] Comprobar que un logro se desbloquea en Steam.
- [ ] Hacer una compra completa en modo de pruebas.
- [ ] Buscar «Estirpe» en ambas tiendas y en el registro de marcas de tu país.
- [ ] Rellenar el correo de soporte.
- [ ] Decidir el precio del juego.

## 7. Volver a generar el juego

```
pip install -r tools/requirements.txt && sh tools/build_all.sh    # fabrica modelos y texturas en gen/ (unos minutos)
godot --headless --path . --import
godot --headless --path . --export-release Windows build/windows/Estirpe.exe
cp docs/LICENCIAS.txt build/windows/
```

Hace falta Godot 4.7.2 con sus plantillas de exportación. En GitHub también lo hace `.github/workflows/estirpe-windows.yml`. Windows puede avisar de «editor desconocido» al abrir el `.exe` fuera de las tiendas; se evita con un certificado de firma de código, que es opcional.
