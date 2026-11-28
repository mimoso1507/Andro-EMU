# Andro-EMU

Front end y launcher para Android al estilo de los front ends de emulación de escritorio:
escanea tus carpetas de ROMs, muestra tus sistemas en un carrusel, lanza cada juego en el
emulador que elijas y trata tus juegos/apps Android instalados como un sistema más.
Diseño propio (no usa recursos de ES-DE ni de Batocera).

## Funciones

- **37 sistemas** reconocidos de serie (NES a Switch, arcade, DOS, ScummVM…) más el sistema **Android**.
- **Lanzamiento por intents** a RetroArch (eligiendo el core) y a más de 20 emuladores standalone
  (PPSSPP, DuckStation, NetherSX2, Dolphin, Azahar, Eden, Redream, Flycast, DraStic, melonDS, M64Plus FZ…),
  más la opción "Abrir con…" de Android.
- **Emulador por sistema y por juego.**
- **Apps Android como consola**: solo juegos, todas las apps o las que elijas; icono como carátula o
  carátulas de SteamGridDB / IGDB.
- **Scraper**: ScreenScraper (con hash CRC/MD5) y TheGamesDB para ROMs; SteamGridDB e IGDB para apps.
  Elige qué medios y qué metadatos descargar, regiones, idioma, hilos, reintentos, solo Wi‑Fi…
- **Mandos Bluetooth**: buscar, emparejar, reconectar y olvidar mandos sin salir de la app, y ver qué mandos hay conectados.
- **Se puede usar como pantalla de inicio** (launcher HOME), también en Android TV.
- **Colecciones**: favoritos, recientes, todos, más jugados, sin jugar y colecciones propias.
- **Ajustes al estilo Batocera** (unas 120 opciones), entre ellas:
  - Vistas de sistemas (carrusel, vertical, cuadrícula, lista) y de juegos (detalles, cuadrícula, carátula grande, compacta), también por sistema.
  - 10 paletas, temas externos, color de acento, tamaño de letra, esquinas, fondo (degradado, color del sistema, fanart, imagen propia).
  - Animaciones y transiciones, reloj, batería, barra de ayuda, letra gigante al desplazarse.
  - Ordenación (12 criterios, por sistema), filtros (favoritos, género, jugadores, valoración, sin jugar), búsqueda, ignorar artículos.
  - Reasignación completa de botones del mando, intercambiar A/B, saltos con L/R y por letra con L2/R2.
  - Salvapantallas (atenuar, negro, pase de carátulas, juego aleatorio), sonidos de navegación.
  - Modos Kiosco e Infantil con PIN, juegos ocultos y aptos para niños.
  - Edición de metadatos (los campos editados quedan protegidos frente al scraper), carátula desde archivo.
  - Exportar/importar ajustes.

## Organización de carpetas

```
/storage/emulated/0/ROMs/          ← carpeta de ROMs (configurable, admite varias)
    snes/  megadrive/  psx/  gba/  arcade/  …
/storage/emulated/0/Andro-EMU/     ← carpeta de configuración (configurable)
    themes/<mi-tema>/theme.json
    custom_emulators.json
    custom_systems.json
```

En *Ajustes › Biblioteca y carpetas › Crear carpetas de sistemas* se crean todas las subcarpetas.
La primera vez Android pedirá el permiso de **acceso a todos los archivos**.

## Emuladores propios (`custom_emulators.json`)

Si un emulador cambia su paquete o actividad, o quieres añadir otro, defínelo así:

```json
[
  {
    "id": "mi_psp",
    "name": "Mi PPSSPP",
    "systems": ["psp"],
    "spec": {
      "packageName": "org.ppsspp.ppsspp",
      "activity": "org.ppsspp.ppsspp.PpssppActivity",
      "action": "VIEW",
      "data": "%ROMSAF%",
      "extras": {}
    }
  }
]
```

Marcadores: `%ROM%` (ruta), `%ROMURI%` (content:// propio con permiso), `%ROMSAF%` (content:// del
almacenamiento de Android), `%ROMFILE%` (file://), `%BASENAME%`, `%FILENAME%`, `%ROMDIR%`,
`%CORE%`, `%RAPKG%`.

## Temas (`themes/<nombre>/theme.json`)

```json
{
  "name": "Mi tema",
  "base": "midnight",
  "colors": { "primary": "#FF4081", "background": "#101010" },
  "backgroundImage": "fondo.jpg",
  "cornerRadius": 20,
  "systems": {
    "snes": { "color": "#5B4FD8", "logo": "logos/snes.png", "background": "fondos/snes.jpg" }
  }
}
```

## Scraper

Cada servicio pide sus propias credenciales (se ponen en *Ajustes › Scraper › Opciones*):

- **ScreenScraper**: usuario/contraseña y credenciales de desarrollador (devid/devpassword).
- **TheGamesDB**: API key.
- **SteamGridDB**: API key (Preferencias › API).
- **IGDB**: Client ID y Client Secret de una app de Twitch.

## Botones por defecto

| Botón | Acción |
|---|---|
| A | Aceptar / jugar |
| B | Atrás |
| START | Menú principal |
| SELECT | Opciones del juego o lista |
| Y | Favorito |
| X | Buscar |
| L1 / R1 | Página arriba / abajo (sistema anterior/siguiente en el carrusel) |
| L2 / R2 | Letra anterior / siguiente |
| L3 | Aleatorio |

Todo se puede cambiar en *Ajustes › Mandos y botones*.

## Compilar

Requiere JDK 17 y el SDK de Android (o Android Studio).

```
./gradlew assembleDebug
```

Cada push compila el APK en GitHub Actions; se descarga desde la pestaña *Actions* › *Build APK* › artefacto `Andro-EMU-apk`.
