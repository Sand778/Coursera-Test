# Estirpe: Diez Milenios

Juego de construcción, dinastía y estrategia para Windows. Empiezas con una familia nómada en la Edad de Piedra y la llevas, durante diez capítulos de mil años, hasta otras galaxias. Hecho con [Godot 4.7.2](https://godotengine.org). En español e inglés.

## Jugar

Descomprime el `.zip` de Windows y abre `Estirpe.exe`. `Estirpe.pck` tiene que estar en la misma carpeta. No hay que instalar nada.

| Tecla | Acción |
|---|---|
| Espacio | Pausa |
| 1 a 5 | Velocidad del tiempo |
| Ratón, rueda, W A S D | Mover y acercar la cámara |
| F R K T G E C M J B L H X | Familia, reino, corte, saberes, equipos, ejércitos, casas, comercio, creencias, bolsa, libro, hazañas, espacio |
| V | Entrar en la ciudad |
| Inicio | Ir a la capital |
| Esc | Cerrar o menú |

Las partidas se guardan en `%APPDATA%\Estirpe\saves`.

## Desarrollar

Los modelos 3D y las texturas se fabrican con código en `gen/`, que no está en el repositorio. Créalos la primera vez (unos minutos):

```
pip install -r tools/requirements.txt && sh tools/build_all.sh
godot --headless --path . --import
godot --path .                         # abre el juego
bash tests/check.sh                    # revisa y compila todos los scripts
cd server && node --test               # pruebas del servidor de compras
godot --headless --path . -s tests/sim_run.gd -- seed=1 years=10050    # una partida entera sin gráficos
godot --headless --path . --export-release Windows build/windows/Estirpe.exe
```

| Carpeta | Contenido |
|---|---|
| `src/core` | Simulación: mundo, familia, corte, creencias, guerra, economía, crónica, memoria de las casas |
| `src/world` | Mapa, ciudades, batallas, personas, cielo y clima |
| `tools/forge` | Taller de modelos 3D: edificios, árboles, vehículos, reliquias y materiales |
| `art` | Modelos y texturas de origen |
| `src/ui` | Ventanas y pantallas |
| `src/platform` | Audio, logros y tiendas (Steam, Epic, modo de prueba) |
| `server` | Servidor de compras para Steam |
| `store_kit` | Imágenes, textos y logros para las tiendas |
| `tools` | Generadores del mapa, los iconos, la música y el arte |
| `tests` | Comprobaciones, partidas automáticas y capturas |

Para publicarlo, sigue [docs/PUBLICAR.md](docs/PUBLICAR.md). Las licencias de terceros están en [docs/LICENCIAS.txt](docs/LICENCIAS.txt).
