# Eden (Switch)

1. Necesita **prod.keys** y el **firmware** sacados de TU Switch (Andro-EMU no los incluye).
   Eden › Ajustes › Instalar claves / Instalar firmware.
2. Gráficos: Vulkan, resolución **0.75x–1x**, precisión de GPU **Normal**, ASTC por CPU.
   La GPU Mali-G610 no admite los controladores Turnip (solo Adreno): el rendimiento depende mucho del juego.
3. Mandos: tus **Joy-Con sí sirven** (Android los ve como mandos separados).
   * Jugador con un solo Joy-Con en horizontal: en Eden elige "Joy-Con único (izq./der.)".
   * Pareja de Joy-Con como un mando: no la combina Android; usa un DS4 como "Pro Controller".
4. Empieza por juegos 2D o ligeros (Mario Kart 8 puede ir, Zelda TOTK no).

## Archivo listo para pegar
`config/config.ini` trae los ajustes de esta guía. Abre Eden una vez, ciérralo y cópialo en
`Android/data/<paquete de Eden>/files/config/config.ini` (haz copia del original antes).
Android 11+ protege `Android/data`: usa un explorador con acceso a esa carpeta (X-plore, MiXplorer)
o conecta la BOX a la PC. Las claves y llaves (`prod.keys`) se instalan desde el propio Eden.
