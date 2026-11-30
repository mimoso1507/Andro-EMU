# Paquete de configuraciones Andro-EMU para la X5 Pro

Pensado para la TV box **X5 Pro** (Rockchip RK3588S, Mali-G610 MP4, 8 GB RAM, Android 12, salida 4K).
**No incluye ROMs, BIOS ni APKs.** Los emuladores se instalan desde *Ajustes › Instalar emuladores* en Andro-EMU.

## Qué hay aquí

| Carpeta | Emulador | Cómo se aplica |
|---|---|---|
| `retroarch/` | RetroArch (casi todas las consolas retro) | Se aplica solo desde Andro-EMU (botón "Ajustes recomendados X5 Pro") o copiando el .cfg |
| `dolphin/` | Dolphin (GameCube y Wii) | Importar `dolphin-x5pro.zip` desde Dolphin |
| `nethersx2/` | NetherSX2 (PS2) | Guía de ajustes |
| `aps3e/` | aPS3e (PS3) | Guía de ajustes |
| `ppsspp/` | PPSSPP (PSP) | Copiar `ppsspp.ini` a `PSP/SYSTEM/` |
| `duckstation/` | DuckStation (PS1) | Guía de ajustes |
| `azahar/` | Azahar (3DS) | Guía de ajustes |
| `eden/` | Eden (Switch) | Guía de ajustes |
| `cemu/` | Cemu (Wii U) | Guía de ajustes |
| `winlator/` | Winlator Cmod (juegos de Windows) | Guía + cómo crear accesos para Andro-EMU |
| `otros/` | Redream, Flycast, MAME4droid, DraStic, melonDS, M64Plus FZ, Yaba Sanshiro | Consejos rápidos |
| `mandos/` | Joy-Con, DualShock 4, mandos PS3 genéricos, DolphinBar, BlueRetro + teclas rápidas (`hotkeys.md`) | Guía de mandos y hotkeys |

## Importante sobre Android 11 o superior
Android no deja que otras apps (ni Andro-EMU) escriban dentro de `Android/data/<emulador>`.
Por eso cada emulador se configura **desde su propio menú** o con su función de **importar**.
Las guías indican exactamente qué tocar. Si un emulador permite elegir carpeta de usuario
(PPSSPP, Dolphin, Azahar), elige una en `/storage/emulated/0/` y así podrás copiar archivos.

## Carpetas recomendadas en la BOX o en el disco SATA
```
ROMs/
  psx/  ps2/  ps3/  psp/  gc/  wii/  wiiu/  n3ds/  switch/  dreamcast/  windows/ ...
  psx/media/covers/<juego>.png      (imágenes locales opcionales)
  psx/media/videos/<juego>.mp4      (vídeos locales opcionales)
Andro-EMU/bios/                      (BIOS de tus consolas, se comprueban por MD5)
```
Andro-EMU detecta el disco SATA o un pendrive automáticamente si tiene una carpeta `ROMs`.

## Valores de rendimiento
Son puntos de partida probados en hardware RK3588 equivalente; cada juego es distinto.
Si un juego va lento, baja primero la resolución interna; si hay tirones de compilación de
shaders, activa los "ubershaders"/compilación asíncrona que indica cada guía.
