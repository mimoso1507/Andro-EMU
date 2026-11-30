# Dolphin (GameCube y Wii) en la X5 Pro

Instala **Dolphin oficial** (versión de desarrollo reciente). Andro-EMU lo abre directamente.

## Importar la configuración
1. Copia `dolphin-x5pro.zip` a la BOX (por ejemplo a `Download/`).
2. Dolphin › ⚙ Configuración › **Datos de usuario › Importar datos de usuario** › elige el zip.
   (Importar REEMPLAZA tu configuración de Dolphin: exporta la tuya antes si la tienes).

El zip contiene `Config/Dolphin.ini`, `Config/GFX.ini` y perfiles de mando en `Config/Profiles/`.

## Ajustes que aplica
* Vídeo: **Vulkan**, resolución interna **2x** (GameCube) — para Wii exigentes baja a 1x.
* Sombreadores: **compilación asíncrona (ubershaders híbridos)** → sin tirones la primera vez.
* CPU: JIT ARM64, sincronizar hilos de GPU activado.
* Audio: estirado de audio activado (evita chasquidos si baja la velocidad).

## Mandos de Wii (elige en Controles › Wii Remote 1–4 › Perfil)
| Perfil | Para |
|---|---|
| `Andro-EMU Wiimote + Nunchuk` | Mayoría de juegos 3D (Mario Galaxy, Zelda, Wipeout…) |
| `Andro-EMU Wiimote horizontal` | Juegos clásicos (New Super Mario Bros., Mario Kart con mando "volante") |
| `Andro-EMU Classic Controller` | Juegos que lo admiten (Mario Kart Wii, Smash, Xenoblade) |
| Wii Remote real | **DolphinBar en modo 4**: en Wii Remote 1 elige "Wii Remote real" |

Los perfiles usan el mando Android genérico (DualShock 4, mandos PS3, Joy-Con).
Con un Joy-Con suelto no se puede simular el Nunchuk junto a un Wiimote real: usa un mando completo
(DS4) con el perfil Wiimote + Nunchuk, o el Wiimote real con un Nunchuk real.

## Netplay
Dolphin Android trae Netplay, pero entre BOX (ARM) y PC (x86) puede desincronizarse.
Para jugar en familia, Mario Kart Wii a pantalla partida en la BOX (4 mandos) es lo más estable.
