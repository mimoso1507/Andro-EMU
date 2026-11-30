# RetroArch en la X5 Pro

## Lo más fácil
En Andro-EMU: **Ajustes › RetroArch: Por defecto › "Ajustes recomendados X5 Pro"**.
Andro-EMU genera un .cfg en cada lanzamiento que carga tu `retroarch.cfg` y aplica encima estos valores.
Tu configuración de RetroArch no se toca.

## A mano
`retroarch-x5pro.cfg` contiene los mismos valores. En RetroArch:
*Menú principal › Configuración › Cargar configuración* o copia las líneas al final de tu `retroarch.cfg`.

## Cores recomendados (descárgalos en *Actualizador en línea › Descargador de cores*)
| Sistema | Core | Resolución recomendada |
|---|---|---|
| NES / SNES / MD / GB / GBA | fceumm, snes9x, genesis_plus_gx, gambatte, mgba | Nativa + run-ahead 1 frame |
| PS1 | swanstation (o pcsx_rearmed para Netplay) | 4x |
| N64 | mupen64plus_next (GLideN64) | 2x |
| Dreamcast | flycast | 3x (1920x1440) |
| PSP | ppsspp | 3x |
| GameCube / Wii | dolphin (o Dolphin standalone, mejor) | 2x GC, 1x–2x Wii |
| Arcade / Neo Geo | fbneo | Nativa |
| Saturn | yabasanshiro | Nativa |

## Combos útiles (mandos sin botón Home)
* Menú de RetroArch: **L3 + R3**
* Salir del juego: **mantener Start** (configurable en Andro-EMU)
