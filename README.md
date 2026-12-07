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

## Novedades: gran actualización

- **Discos externos**: pendrive, SD y disco USB/SATA se detectan solos (carpeta `ROMs`, `Juegos`… o sistemas en la raíz). Reescaneo al conectar; los juegos de un disco desconectado conservan favoritos y estadísticas.
- **Nuevos sistemas**: PS3 (aPS3e, carpeta o ISO), Wii U (Fractal o Cemu), Windows (Winlator Cmod con accesos `.desktop`). Intenciones de lanzamiento corregidas para PPSSPP, DuckStation, Azahar, DraStic, Eden, Dolphin (TV), MAME4droid y melonDS.
- **Ajustes de RetroArch por consola y "Por defecto"**: tipo de mando (Wiimote vertical/horizontal, + Nunchuk, Classic, Wiimote real…), proporción, resolución interna (nativa, 2x, 3x, 4x), latencia, partidas, combos… y cualquier clave de `retroarch.cfg` u opción de core. Lo de la consola manda sobre lo global. Andro-EMU genera un `.cfg` por lanzamiento con `#include` de tu `retroarch.cfg` (no lo modifica).
- **Multijugador por consola**: número de jugadores (hasta 8) y multitap de PS1 en el puerto 1, 2 o ambos (SwanStation, PCSX-ReARMed, Beetle PSX) y Super Multitap de SNES. En PS2 se activa dentro de NetherSX2 (guía en el paquete).
- **Remapeo de todos los botones** por jugador (J1–J8) para RetroArch, con atajo estilo Nintendo.
- **Teclas rápidas (hotkeys)** estilo Batocera: Home (o Select) + botón para salir, guardar, cargar, menú, avance rápido…, configurables; guía para emuladores aparte en `config-pack/mandos/hotkeys.md`.
- **Jugadores y mandos**: automático por orden de conexión o manual J1–J4 (reserva de mandos de RetroArch 1.17+).
- **Netplay**: "Jugar en red (anfitrión)" en las opciones de cada juego, con IP de la BOX, auto-anfitrión y **kit** (`netplay-kit.zip`) con `.bat` para laptops Windows, guía para el celular y enlaces oficiales de la misma versión de RetroArch.
- **Vistas por consola**: lista con detalles, lista compacta, cuadrícula, carrusel horizontal y vertical, con "Por defecto".
- **Sistemas visibles**: SELECT en el carrusel principal.
- **10 temas completos** (colores, vista de juegos, tamaños de carátula/vídeo, letra) + **editor**, guardar, exportar `.zip` e importar.
- **Imágenes y vídeos locales** por nombre del ROM (`juego.png`, `juego.mp4`, `media/covers/`, `media/videos/`, `<config>/media/<sistema>/<tipo>/`) y **vídeo en el detalle** del juego.
- **Instalar emuladores**: qué falta por consola y enlace oficial (Google Play o web); tú confirmas.
- **Comprobar BIOS** por MD5 (no se descargan BIOS).
- **Paquete de configuraciones X5 Pro** en [`config-pack/`](config-pack/LEEME.md) (Dolphin importable, PPSSPP, guías de NetherSX2, aPS3e, Eden, Cemu, Winlator, mandos…).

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
