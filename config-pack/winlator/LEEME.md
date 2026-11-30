# Winlator Cmod (juegos de Windows)

## Contenedor recomendado para la X5 Pro
| Opción | Valor |
|---|---|
| Resolución de pantalla | 1280x720 (subir a 1600x900 en juegos ligeros) |
| Controlador gráfico | **VirGL** (DirectX 9 / OpenGL) o **DXVK + Vulkan del sistema** (DirectX 10/11) |
| Versión DXVK | 1.10.x (la más compatible con Mali) |
| Box64 preset | Rendimiento (Performance) |
| Núcleos CPU | 4-7 (los grandes A76) |
| Memoria de vídeo | 2048 MB |
| Audio | ALSA |

## Lanzar desde Andro-EMU
1. En Winlator instala o copia el juego dentro del contenedor y crea su **acceso directo** (Shortcuts).
2. En el acceso: menú ⋮ › **Exportar a la pantalla de inicio / Exportar acceso** → genera un archivo `.desktop`.
3. Copia ese `.desktop` a `ROMs/windows/`. Andro-EMU lo mostrará como juego y lo abrirá con Winlator Cmod.

## Mandos
Winlator Cmod: Ajustes › Controladores de entrada › activa "Mando XInput" y asigna tu mando.
El DS4 funciona directamente como mando de Xbox.

## ¿Por qué no hay archivo para pegar?
Este emulador guarda sus ajustes dentro de la app (preferencias internas, base de datos o una carpeta a la que
otras apps no pueden escribir sin root), así que no hay un archivo que se pueda copiar y pegar de forma segura.
Sigue los pasos de arriba dentro del emulador: se hace una sola vez.
