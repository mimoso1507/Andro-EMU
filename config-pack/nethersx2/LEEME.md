# NetherSX2 (PS2) en la X5 Pro

1. Al abrir por primera vez elige tu **BIOS de PS2** (sácala de tu consola; Andro-EMU no la incluye).
2. Ajustes globales recomendados:

| Sección | Opción | Valor |
|---|---|---|
| Gráficos | Renderizador | **Vulkan** |
| Gráficos | Resolución interna | **2x (720p)**; juegos ligeros 3x (1080p) |
| Gráficos | Filtrado bilineal | Suave (PS2) |
| Gráficos | Precisión de mezcla | Básica |
| Emulación | EE Cycle Rate | 0 (normal) — si un juego va lento, -1 |
| Emulación | EE Cycle Skip | 0 |
| Emulación | Hilo MTVU (VU1 en hilo) | **Activado** |
| Emulación | Fast CDVD | Desactivado (activar solo si carga lento) |
| Audio | Latencia | 60–80 ms |

3. Por juego (mantener pulsado el juego › Propiedades) puedes bajar a 1x los muy exigentes
   (Gran Turismo 4, God of War II, Shadow of the Colossus).

**LAN/Netplay:** NetherSX2 no tiene juego en red. Los juegos de PS2 con multijugador local
se juegan a pantalla partida en la BOX con varios mandos.

**Multitap (más de 2 jugadores):** Ajustes › Controladores (Controller Settings) › Multitap.
- Puerto 1: jugadores 1A, 1B, 1C, 1D + el mando del puerto 2 (hasta 5).
- Puerto 2: el mando del puerto 1 + 2A, 2B, 2C, 2D (hasta 5).
- Ambos: hasta 8 jugadores.
Luego asigna cada mando a su ranura en ese mismo menú. Actívalo solo en juegos que lo admiten
(TimeSplitters 2, Crash Nitro Kart, FIFA, Bomberman Kart…): algunos no arrancan con el multitap puesto.

## ¿Por qué no hay archivo para pegar?
Este emulador guarda sus ajustes dentro de la app (preferencias internas, base de datos o una carpeta a la que
otras apps no pueden escribir sin root), así que no hay un archivo que se pueda copiar y pegar de forma segura.
Sigue los pasos de arriba dentro del emulador: se hace una sola vez.
