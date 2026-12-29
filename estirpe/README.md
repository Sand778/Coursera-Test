# Estirpe: Diez Milenios

Juego de construcción, dinastía y estrategia para Windows. Empiezas con una familia nómada en la Edad de Piedra y la llevas, durante diez capítulos de mil años, hasta otras galaxias. Hecho con [Godot 4.7.2](https://godotengine.org). En español e inglés.

## Jugar

Descomprime el `.zip` de Windows y abre `Estirpe.exe`. `Estirpe.pck` tiene que estar en la misma carpeta. No hay que instalar nada.

| Tecla | Acción |
|---|---|
| Espacio | Pausa |
| 1 a 5 | Velocidad del tiempo |
| Ratón, rueda, W A S D | Mover y acercar la cámara |
| F R T G E C M B L X | Familia, reino, saberes, equipos, ejércitos, casas, comercio, bolsa, libro, espacio |
| V | Entrar en la ciudad |
| Inicio | Ir a la capital |
| Esc | Cerrar o menú |

Las partidas se guardan en `%APPDATA%\Estirpe\saves`.

## Desarrollar

```
godot --headless --path . --import     # la primera vez
godot --path .                         # abre el juego
bash tests/check.sh                    # revisa y compila todos los scripts
cd server && node --test               # pruebas del servidor de compras
godot --headless --path . -s tests/sim_run.gd -- seed=1 years=10050    # una partida entera sin gráficos
godot --headless --path . --export-release Windows build/windows/Estirpe.exe
```

| Carpeta | Contenido |
|---|---|
| `src/core` | Simulación: mundo, familia, guerra, economía, crónica, memoria de las casas |
| `src/world` | Mapa, ciudades y modelos 3D generados por código |
| `src/ui` | Ventanas y pantallas |
| `src/platform` | Audio, logros y tiendas (Steam, Epic, modo de prueba) |
| `server` | Servidor de compras para Steam |
| `store_kit` | Imágenes, textos y logros para las tiendas |
| `tools` | Generadores del mapa, los iconos, la música y el arte |
| `tests` | Comprobaciones, partidas automáticas y capturas |

Para publicarlo, sigue [docs/PUBLICAR.md](docs/PUBLICAR.md). Las licencias de terceros están en [docs/LICENCIAS.txt](docs/LICENCIAS.txt).
