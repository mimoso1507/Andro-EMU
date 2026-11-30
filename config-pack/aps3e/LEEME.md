# aPS3e (PS3) en la X5 Pro

1. Descarga el firmware oficial **PS3UPDAT.PUP** desde la web de PlayStation (es gratis y oficial) e instálalo en aPS3e:
   menú › Instalar firmware.
2. Juegos: carpeta del juego (con `PS3_GAME`) o ISO. Ponlos en `ROMs/ps3/` y Andro-EMU elige el modo adecuado.
3. Ajustes recomendados (Configuración global):

| Opción | Valor |
|---|---|
| Renderizador | Vulkan |
| Escala de resolución | 100 % (720p). Juegos 2D ligeros: 150 % |
| Decodificador PPU | LLVM recompiler |
| Decodificador SPU | LLVM recompiler (si falla, ASMJIT) |
| Hilos SPU preferidos | 2 |
| Bloques SPU | Mega |
| Limitador de fotogramas | Auto |
| Compilación de shaders | Asíncrona |

4. La primera vez cada juego compila (PPU/SPU): puede tardar varios minutos. Es normal.
5. La compatibilidad en Mali-G610 es limitada: prueba juegos 2D y de PS3 "ligeros" primero.
