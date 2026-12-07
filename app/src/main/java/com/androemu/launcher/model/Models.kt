package com.androemu.launcher.model

import kotlinx.serialization.Serializable

/** Id reservado para el sistema virtual que agrupa las apps/juegos Android instalados. */
const val ANDROID_SYSTEM_ID = "android"

enum class SystemKind { ROMS, ANDROID_APPS, COLLECTION }

/**
 * Definición de un sistema (consola, ordenador, arcade...).
 * [folders] son los nombres de carpeta que se reconocen dentro de una raíz de ROMs.
 */
@Serializable
data class GameSystem(
    val id: String,
    val name: String,
    val manufacturer: String = "",
    val year: Int = 0,
    val folders: List<String> = listOf(id),
    val extensions: List<String> = emptyList(),
    /** Color de acento en formato #RRGGBB, se usa en el carrusel si el tema no define uno. */
    val color: String = "#7C5CFF",
    val shortName: String = name,
    val retroarchCores: List<String> = emptyList(),
    val standaloneEmulators: List<String> = emptyList(),
    val screenScraperId: Int = 0,
    val theGamesDbId: Int = 0,
    val kind: SystemKind = SystemKind.ROMS,
    val description: String = "",
)

enum class MediaType(val label: String) {
    BOX_FRONT("Carátula frontal"),
    BOX_BACK("Carátula trasera"),
    SCREENSHOT("Captura"),
    TITLE_SCREEN("Pantalla de título"),
    LOGO("Logo / wheel"),
    FANART("Fanart / fondo"),
    MARQUEE("Marquesina"),
    VIDEO("Vídeo"),
}

@Serializable
data class Game(
    /** Ruta absoluta del ROM, o "app:<paquete>" para apps Android. */
    val id: String,
    val systemId: String,
    val path: String,
    val fileName: String,
    val name: String,
    val description: String = "",
    val developer: String = "",
    val publisher: String = "",
    val genre: String = "",
    val players: String = "",
    val releaseYear: Int = 0,
    /** 0..1 */
    val rating: Float = 0f,
    val favorite: Boolean = false,
    val hidden: Boolean = false,
    val kidGame: Boolean = false,
    val playCount: Int = 0,
    val lastPlayed: Long = 0L,
    val emulatorOverride: String? = null,
    val media: Map<MediaType, String> = emptyMap(),
    val scraped: Boolean = false,
    val fileSize: Long = 0L,
    val packageName: String? = null,
    /** Campos editados a mano: el scraper no los pisa. */
    val lockedFields: Set<String> = emptySet(),
    /** El juego está en una unidad externa que ahora no está conectada. */
    val offline: Boolean = false,
) {
    val isAndroidApp: Boolean get() = packageName != null
    val sortName: String get() = name.lowercase()
}

enum class LaunchAction(val intentAction: String) {
    MAIN("android.intent.action.MAIN"),
    VIEW("android.intent.action.VIEW"),
    NFC_TECH("android.nfc.action.TECH_DISCOVERED"),
    APS3E("aenu.intent.action.APS3E"),
    MELONDS("me.magnum.melonds.LAUNCH_ROM"),
}

/**
 * Plantilla de lanzamiento de un emulador. Los valores admiten marcadores:
 *  %ROM%        ruta absoluta del archivo
 *  %ROMURI%     content:// a través del FileProvider de Andro-EMU (con permiso de lectura)
 *  %ROMSAF%     content:// del proveedor de almacenamiento de Android (como lo usa el selector de archivos)
 *  %ROMTREE%    content:// del juego dentro de la carpeta que el emulador ya tiene permitida
 *               (la que se añadió en su lista de juegos); si no hay ninguna, igual que %ROMSAF%
 *  %ROMFILE%    file:// de la ruta
 *  %BASENAME%   nombre sin extensión
 *  %FILENAME%   nombre con extensión
 *  %ROMDIR%     carpeta del archivo
 *  %CORE%       core de RetroArch (sin sufijo)
 *  %RAPKG%      paquete de RetroArch configurado en Ajustes
 */
@Serializable
data class LaunchSpec(
    val packageName: String,
    val activity: String? = null,
    val action: LaunchAction = LaunchAction.VIEW,
    val data: String? = null,
    val mimeType: String? = null,
    val extras: Map<String, String> = emptyMap(),
    val boolExtras: Map<String, Boolean> = emptyMap(),
    val categories: List<String> = emptyList(),
    val clearTask: Boolean = true,
    val grantUri: Boolean = true,
    /** Muestra el selector "Abrir con" de Android en lugar de lanzar un paquete concreto. */
    val chooser: Boolean = false,
)

@Serializable
data class EmulatorDef(
    val id: String,
    val name: String,
    /** Sistemas en los que se ofrece. Vacío = todos. */
    val systems: List<String> = emptyList(),
    val spec: LaunchSpec,
    /** Paquetes alternativos (p. ej. versión de pago/fork) que se prueban si el principal no está. */
    val altPackages: List<String> = emptyList(),
    val notes: String = "",
    val core: String? = null,
    val custom: Boolean = false,
    /** Si no está vacío, solo se ofrece para archivos con estas extensiones (p. ej. ISO vs carpeta). */
    val onlyExtensions: List<String> = emptyList(),
)

@Serializable
data class CustomCollection(
    val id: String,
    val name: String,
    val gameIds: List<String> = emptyList(),
)
