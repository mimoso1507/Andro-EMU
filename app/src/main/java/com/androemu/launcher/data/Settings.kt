package com.androemu.launcher.data

import android.content.Context
import com.androemu.launcher.input.InputAction
import com.androemu.launcher.model.MediaType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

enum class StartupView(val label: String) {
    SYSTEMS("Lista de sistemas"), LAST_SYSTEM("Último sistema usado"), FAVORITES("Favoritos"),
    ALL_GAMES("Todos los juegos"), ANDROID("Apps Android")
}

enum class UiMode(val label: String) {
    FULL("Completo"), KIOSK("Kiosco (sin ajustes)"), KID("Infantil (solo juegos para niños)")
}

enum class SystemViewStyle(val label: String) {
    CONTROLLERS("Carrusel de mandos"), CONSOLES("Carrusel de consolas"), CAROUSEL("Carrusel horizontal"), VERTICAL("Carrusel vertical"), GRID("Cuadrícula"), LIST("Lista")
}

enum class GameViewStyle(val label: String) {
    DETAILED("Lista con detalles"), COMPACT("Lista compacta"), GRID("Cuadrícula de carátulas"),
    BIG_COVER("Carrusel horizontal"), CAROUSEL_V("Carrusel vertical")
}

enum class UiFont(val label: String) {
    DEFAULT("Del sistema"), SANS("Sans"), SERIF("Con serifa"), MONO("Monoespaciada (retro)"), CURSIVE("Manuscrita")
}

enum class BackgroundStyle(val label: String) {
    GRADIENT("Degradado"), SOLID("Color sólido"), SYSTEM_COLOR("Color del sistema"), FANART("Fanart del juego"), IMAGE("Imagen propia")
}

enum class CoverAspect(val label: String, val ratio: Float) {
    BOX("Caja (3:4)", 0.75f), SQUARE("Cuadrada", 1f), WIDE("Panorámica (16:9)", 16f / 9f), CD("CD (1:1 con borde)", 1f)
}

enum class ListDensity(val label: String) { COMPACT("Compacta"), NORMAL("Normal"), LARGE("Grande") }

enum class SortOrder(val label: String) {
    NAME_ASC("Nombre A→Z"), NAME_DESC("Nombre Z→A"), RATING("Valoración"), RELEASE_NEW("Más recientes"),
    RELEASE_OLD("Más antiguos"), PLAY_COUNT("Más jugados"), LAST_PLAYED("Jugados recientemente"),
    DEVELOPER("Desarrollador"), GENRE("Género"), PLAYERS("Jugadores"), FILE_SIZE("Tamaño de archivo"), SYSTEM("Sistema")
}

enum class AndroidAppsMode(val label: String) {
    GAMES_ONLY("Solo juegos"), ALL("Todas las apps"), SELECTED("Solo las que yo elija")
}

enum class ScraperSource(val label: String) { SCREENSCRAPER("ScreenScraper"), THEGAMESDB("TheGamesDB") }

enum class AppScraperSource(val label: String) { STEAMGRIDDB("SteamGridDB"), IGDB("IGDB"), BOTH("IGDB + SteamGridDB"), NONE("Ninguno") }

enum class ScreensaverType(val label: String) { DIM("Atenuar"), BLACK("Negro"), SLIDESHOW("Pase de carátulas"), RANDOM_INFO("Juego aleatorio con info") }

enum class CollectionsPosition(val label: String) { START("Al principio"), END("Al final"), HIDDEN("Ocultas") }

enum class TransitionStyle(val label: String) { SLIDE("Deslizar"), FADE("Fundido"), SCALE("Zoom"), NONE("Sin animación") }

@Serializable
data class AppSettings(
    // --- Biblioteca / carpetas ---
    val romRoots: List<String> = listOf("/storage/emulated/0/ROMs"),
    // Unidades externas (SD, pendrive, disco USB/SATA)
    val autoDetectExternal: Boolean = true,
    val externalRomFolderNames: List<String> = listOf("ROMs", "roms", "Roms", "Juegos", "Games"),
    val scanExternalRoot: Boolean = true,
    val scanInternalAuto: Boolean = false,
    val rescanOnMount: Boolean = true,
    val keepOfflineGames: Boolean = true,
    val showOfflineGames: Boolean = false,
    val configDir: String = "/storage/emulated/0/Andro-EMU",
    val mediaDir: String = "",
    val scanOnStartup: Boolean = true,
    val scanSubfolders: Boolean = true,
    val maxScanDepth: Int = 4,
    val scanHiddenFiles: Boolean = false,
    val hideMultiDiscFiles: Boolean = true,
    val ignoredFolders: List<String> = listOf("media", "images", "videos", "manuals", "downloaded_images", "downloaded_media", "bios", "covers", "screenshots", "snaps", "wheel", "marquees", "fanart"),
    val useLocalArt: Boolean = true,
    val hideEmptySystems: Boolean = true,
    val hiddenSystems: Set<String> = emptySet(),
    val systemOrder: List<String> = emptyList(),
    val sortSystemsBy: String = "builtin", // builtin | name | manufacturer | year | custom

    // --- Arranque y modo ---
    val startupView: StartupView = StartupView.SYSTEMS,
    val lastSystem: String = "",
    val uiMode: UiMode = UiMode.FULL,
    val uiPin: String = "",
    val showSplash: Boolean = true,

    // --- Interfaz ---
    val themeId: String = "neon",
    val themePack: String = "",
    val themeName: String = "Neón nocturno",
    val customColors: Map<String, String> = emptyMap(),
    val uiFont: UiFont = UiFont.DEFAULT,
    val carouselSize: Int = 320,
    val listWidth: Float = 0.46f,
    val mediaSize: Float = 0.55f,
    val showVideoInDetail: Boolean = true,
    val videoDelayMs: Int = 1200,
    val videoMuted: Boolean = false,
    val accentOverride: String = "",
    val fontScale: Float = 1f,
    val cornerRadius: Int = 14,
    val systemViewStyle: SystemViewStyle = SystemViewStyle.CONTROLLERS,
    val gameViewStyle: GameViewStyle = GameViewStyle.DETAILED,
    val perSystemGameView: Map<String, GameViewStyle> = emptyMap(),
    val gridColumns: Int = 5,
    val coverAspect: CoverAspect = CoverAspect.BOX,
    val listDensity: ListDensity = ListDensity.NORMAL,
    val backgroundStyle: BackgroundStyle = BackgroundStyle.GRADIENT,
    val backgroundImage: String = "",
    val backgroundDim: Float = 0.55f,
    val animations: Boolean = true,
    val transitionStyle: TransitionStyle = TransitionStyle.SLIDE,
    val animationSpeed: Float = 1f,
    val focusScale: Float = 1.08f,
    val showClock: Boolean = true,
    val clock24h: Boolean = true,
    val showBattery: Boolean = true,
    val showGameCount: Boolean = true,
    val showSystemInfo: Boolean = true,
    val showDescriptions: Boolean = true,
    val showFavoriteBadge: Boolean = true,
    val showRatingStars: Boolean = true,
    val showHelpBar: Boolean = true,
    val showScrollLetter: Boolean = true,
    val marqueeLongTitles: Boolean = true,
    val keepScreenOn: Boolean = false,
    val immersiveMode: Boolean = true,
    val forceLandscape: Boolean = false,

    // --- Ordenación y filtros ---
    val defaultSort: SortOrder = SortOrder.NAME_ASC,
    val perSystemSort: Map<String, SortOrder> = emptyMap(),
    val favoritesFirst: Boolean = false,
    val ignoreArticles: Boolean = true,
    val articles: List<String> = listOf("the", "a", "el", "la", "los", "las", "le", "les", "der", "die", "das"),
    val showHiddenGames: Boolean = false,
    val showOnlyFavorites: Boolean = false,
    val showOnlyScraped: Boolean = false,

    // --- Colecciones ---
    val collectionsPosition: CollectionsPosition = CollectionsPosition.START,
    val showFavoritesCollection: Boolean = true,
    val showRecentCollection: Boolean = true,
    val showAllGamesCollection: Boolean = true,
    val showMostPlayedCollection: Boolean = false,
    val showNeverPlayedCollection: Boolean = false,
    val recentLimit: Int = 50,

    // --- Lanzamiento ---
    val retroarchPackage: String = "com.retroarch.aarch64",
    // Ajustes de RetroArch generados por Andro-EMU (global = "Por defecto", por sistema manda)
    val raGenerateConfig: Boolean = true,
    /** Si es false, Andro-EMU no ofrece núcleos de RetroArch: solo emuladores sueltos. */
    val useRetroArch: Boolean = true,
    /** Consolas que RetroArch puede emular (siempre detrás de los emuladores sueltos). */
    val retroarchSystems: Set<String> = RETROARCH_DEFAULT_SYSTEMS,
    /** Versión de la lista de consolas de RetroArch ya aplicada (para añadir las nuevas a quien actualiza). */
    val retroarchSystemsVersion: Int = 0,
    /**
     * Pasar los juegos con el documento SAF de Android (com.android.externalstorage.documents) en vez
     * del enlace de Andro-EMU. Apagado por defecto: en la X5 Pro los discos USB no se resuelven por SAF.
     */
    val romUriViaSaf: Boolean = false,
    val raBaseConfig: String = "/storage/emulated/0/Android/data/%RAPKG%/files/retroarch.cfg",
    val raGlobal: RaProfile = RaProfile(),
    val raSystems: Map<String, RaProfile> = emptyMap(),
    val playerAssign: PlayerAssign = PlayerAssign.AUTO,
    val playerDevices: Map<Int, String> = emptyMap(),
    // Teclas rápidas (hotkeys) de RetroArch: botón de hotkey + otro botón
    val hotkeysEnabled: Boolean = true,
    val hotkeyButton: String = "110",
    /** Remapeo de botones por jugador (1..4): botón del RetroPad -> botón físico. */
    val padRemap: Map<Int, Map<String, String>> = emptyMap(),
    val hotkeyMap: Map<String, String> = RaCatalog.defaultHotkeys,
    // Netplay (BOX anfitrión en la red local)
    val netplayNick: String = "BOX",
    val netplayPort: Int = 55435,
    val netplayPassword: String = "",
    val netplayAutoHost: Boolean = true,
    val netplayHostDelaySec: Int = 8,
    val netplayPlayers: Int = 4,
    val netplayCores: Map<String, String> = emptyMap(),
    // BIOS
    val biosDirs: List<String> = listOf(
        "/storage/emulated/0/RetroArch/system",
        "/storage/emulated/0/Android/data/%RAPKG%/files/system",
    ),
    val systemEmulator: Map<String, String> = emptyMap(),
    val confirmLaunch: Boolean = false,
    val launchAnimation: Boolean = true,
    val trackPlayStats: Boolean = true,
    val vibrateOnLaunch: Boolean = false,

    // --- Apps Android ---
    val showAndroidSystem: Boolean = true,
    val androidAppsMode: AndroidAppsMode = AndroidAppsMode.GAMES_ONLY,
    val selectedApps: Set<String> = emptySet(),
    val hiddenApps: Set<String> = emptySet(),
    val useAppIconAsFallback: Boolean = true,

    // --- Scraper ---
    val scraperSource: ScraperSource = ScraperSource.SCREENSCRAPER,
    val appScraperSource: AppScraperSource = AppScraperSource.STEAMGRIDDB,
    val ssUser: String = "",
    val ssPassword: String = "",
    val ssDevId: String = "",
    val ssDevPassword: String = "",
    val tgdbApiKey: String = "",
    val sgdbApiKey: String = "",
    val igdbClientId: String = "",
    val igdbClientSecret: String = "",
    val scrapeMedia: Set<MediaType> = setOf(MediaType.BOX_FRONT, MediaType.SCREENSHOT, MediaType.LOGO),
    val scrapeName: Boolean = true,
    val scrapeDescription: Boolean = true,
    val scrapeRating: Boolean = true,
    val scrapeReleaseDate: Boolean = true,
    val scrapeDeveloper: Boolean = true,
    val scrapePublisher: Boolean = true,
    val scrapeGenre: Boolean = true,
    val scrapePlayers: Boolean = true,
    val scrapeOnlyMissing: Boolean = true,
    val overwriteMedia: Boolean = false,
    val overwriteMetadata: Boolean = false,
    val scrapeRegions: String = "eu,us,wor,jp,ss",
    val scrapeLanguage: String = "es",
    val scrapeUseHash: Boolean = true,
    val scrapeMaxHashMb: Int = 64,
    val scrapeThreads: Int = 1,
    val scrapeDelayMs: Int = 300,
    val scrapeRetries: Int = 2,
    val scrapeOnlyWifi: Boolean = false,
    val sgdbGridStyle: String = "600x900",

    // --- Mandos ---
    val keyMap: Map<InputAction, List<Int>> = emptyMap(),
    val swapAcceptBack: Boolean = false,
    val enableTouchButtons: Boolean = true,
    val fastScrollStep: Int = 10,
    /** L1/R1 mantenidos: recorren la lista de uno en uno a alta velocidad (si es false, saltan de [fastScrollStep] en [fastScrollStep]). */
    val fastScrollOneByOne: Boolean = true,
    /** Milisegundos entre juego y juego al mantener L1/R1. */
    val fastScrollIntervalMs: Int = 40,
    /** En la lista de juegos, L2/R2 cambian a la consola anterior/siguiente (si es false, saltan por letra). */
    val l2r2SwitchSystem: Boolean = false,

    // --- Sonido ---
    val navSounds: Boolean = true,
    val navSoundVolume: Int = 40,
    /** Melodía de cada consola al elegirla en el carrusel. */
    val consoleSounds: Boolean = true,
    val consoleSoundVolume: Int = 60,

    // --- Salvapantallas ---
    val screensaverEnabled: Boolean = true,
    val screensaverMinutes: Int = 5,
    val screensaverType: ScreensaverType = ScreensaverType.SLIDESHOW,
    val screensaverInterval: Int = 8,
    val screensaverFavoritesOnly: Boolean = false,
    val screensaverShowInfo: Boolean = true,
)

class SettingsRepository(private val context: Context) {
    private val file = File(context.filesDir, "settings.json")
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppSettings> = _state.asStateFlow()
    val current: AppSettings get() = _state.value

    private fun load(): AppSettings = runCatching {
        (if (file.exists()) AppJson.decodeFromString(AppSettings.serializer(), file.readText()) else AppSettings()).let { st ->
            // Quien actualiza recibe las consolas nuevas de RetroArch (Sega, SNK, Atari) sin perder las que ya eligió.
            if (st.retroarchSystemsVersion < RETROARCH_SYSTEMS_VERSION)
                st.copy(retroarchSystems = st.retroarchSystems + RETROARCH_DEFAULT_SYSTEMS, retroarchSystemsVersion = RETROARCH_SYSTEMS_VERSION)
            else st
        }
    }.getOrElse { AppSettings() }

    fun update(block: (AppSettings) -> AppSettings) {
        _state.update(block)
        save()
    }

    fun reset() {
        _state.value = AppSettings()
        save()
    }

    private fun save() {
        runCatching { file.writeText(AppJson.encodeToString(AppSettings.serializer(), _state.value)) }
    }

    fun exportTo(target: File): Result<File> = runCatching {
        target.parentFile?.mkdirs()
        target.writeText(AppJson.encodeToString(AppSettings.serializer(), _state.value))
        target
    }

    fun importFrom(source: File): Result<Unit> = runCatching {
        val s = AppJson.decodeFromString(AppSettings.serializer(), source.readText())
        _state.value = s
        save()
    }
}

val AppJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
    prettyPrint = true
    isLenient = true
    allowStructuredMapKeys = true
}

/** True si RetroArch puede emular [systemId] según los ajustes. */
/** Nintendo (NES, SNES) y todas las consolas Sega, SNK (Neo Geo) y Atari. */
val RETROARCH_DEFAULT_SYSTEMS: Set<String> = setOf(
    "nes", "snes",
    "mastersystem", "megadrive", "gamegear", "segacd", "sega32x", "saturn", "dreamcast",
    "neogeo", "ngp",
    "atari2600", "atari7800", "lynx",
)
const val RETROARCH_SYSTEMS_VERSION = 2

fun AppSettings.retroarchAllowed(systemId: String): Boolean = useRetroArch && systemId in retroarchSystems
