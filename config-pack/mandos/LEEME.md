# Tus mandos con la X5 Pro

## DualShock 4 (3 mandos)
Emparejar: mantener **Share + PS** hasta que parpadee rápido → Andro-EMU › Mandos Bluetooth.
Funciona en todos los emuladores sin configurar (RetroArch lo autodetecta).

## Joy-Con de Switch (6)
Emparejar: botón pequeño del riel (SYNC) → Mandos Bluetooth. Android ve **cada Joy-Con como un mando**.
* Úsalos en **horizontal, uno por jugador**: perfecto para NES, SNES, Mario Kart, juegos de fiesta.
* En RetroArch se autoconfiguran como mando de 4 botones (stick como cruceta).
* En Eden (Switch): "Joy-Con único" por jugador.
* No hay giroscopio en Android: no sirven como "puntero" de Wii.

## Mandos PS3 genéricos (3)
Los clones de PS3 casi nunca emparejan por Bluetooth en Android. Úsalos **por cable USB**
(funcionan como mando genérico) o a través de tu **BlueRetro**.

## Mayflash DolphinBar (Wiimotes reales)
* Pon la barra en **modo 4** (botón MODE hasta LED 4).
* En **Dolphin**: Controles › Wii Remote 1–4 › "Wii Remote real". Los Wiimotes se emparejan con la barra (botón SYNC).
* Puntero IR real, Nunchuk real y MotionPlus funcionan.
* En RetroArch (core dolphin) elige el tipo de mando "Wiimote real (DolphinBar)" en Ajustes por consola › Wii.

## BlueRetro (ESP32 → PS2 → adaptador USB)
La BOX solo ve el **adaptador USB de PS2**, como un mando genérico.
* En la web de configuración de BlueRetro elige sistema **PS2** y modo **DualShock 2 analógico**.
* En RetroArch: la primera vez, Ajustes › Entrada › Puerto 1 › "Asignar todos los controles" y guarda el autoconfig.
* Así puedes usar cualquier mando Bluetooth que BlueRetro admita (incluidos Wiimotes como mando clásico).

## Asignar jugadores
Andro-EMU › Ajustes › **Jugadores y mandos**: Automático (por orden de conexión) o Manual (J1–J8 por mando).
Requiere RetroArch 1.17 o posterior.
