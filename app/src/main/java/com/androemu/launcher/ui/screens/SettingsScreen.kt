package com.androemu.launcher.ui.screens

import com.androemu.launcher.data.retroarchAllowed
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.VideogameAsset
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.androemu.launcher.AndroEmuApp
import com.androemu.launcher.BuildConfigInfo
import com.androemu.launcher.data.AndroidAppsMode
import com.androemu.launcher.data.AppScraperSource
import com.androemu.launcher.data.AppSettings
import com.androemu.launcher.data.BackgroundStyle
import com.androemu.launcher.data.BuiltInEmulators
import com.androemu.launcher.data.CollectionsPosition
import com.androemu.launcher.data.CoverAspect
import com.androemu.launcher.data.GameViewStyle
import com.androemu.launcher.data.LibraryState
import com.androemu.launcher.data.ListDensity
import com.androemu.launcher.data.ScraperSource
import com.androemu.launcher.data.ScreensaverType
import com.androemu.launcher.data.SortOrder
import com.androemu.launcher.data.StartupView
import com.androemu.launcher.data.StorageVolumes
import com.androemu.launcher.data.SystemViewStyle
import com.androemu.launcher.data.TransitionStyle
import com.androemu.launcher.data.UiMode
import com.androemu.launcher.model.MediaType
import com.androemu.launcher.model.SystemKind
import com.androemu.launcher.ui.Routes
import com.androemu.launcher.ui.components.LocalApp
import com.androemu.launcher.ui.components.LocalSettings
import com.androemu.launcher.ui.theme.Palettes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File

internal fun <E : Enum<E>> choice(title: String, value: E, entries: List<E>, label: (E) -> String, desc: String? = null, onChange: (E) -> Unit) =
    SettingItem.Choice(title, value, entries.map { it to label(it) }, desc, onChange)

internal class PageCtx(
    val app: AndroEmuApp,
    val s: AppSettings,
    val lib: LibraryState,
    val nav: NavHostController,
    val context: Context,
    val scope: CoroutineScope,
    val pickBackground: () -> Unit,
    val askPin: () -> Unit,
    val installedApps: List<com.androemu.launcher.data.InstalledApp>,
    val pickThemeFile: () -> Unit = {},
    /** Abre el navegador de carpetas de Android y entrega la ruta elegida (o un aviso si no se puede usar). */
    val pickFolder: ((String) -> Unit) -> Unit = {},
) {
    fun set(block: (AppSettings) -> AppSettings) = app.settings.update(block)
    fun go(page: String) = nav.navigate(Routes.settings(page))
    fun toast(msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
    fun open(intent: Intent) = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { toast("No se pudo abrir: ${it.message}") }
}

@Composable
fun SettingsScreen(nav: NavHostController, page: String) {
    val app = LocalApp.current
    val s = LocalSettings.current
    val lib by app.library.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pinPrompt by remember { mutableStateOf(false) }

    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) runCatching {
            val f = File(context.filesDir, "background_custom")
            context.contentResolver.openInputStream(uri)!!.use { i -> f.outputStream().use { i.copyTo(it) } }
            app.settings.update { it.copy(backgroundImage = f.absolutePath, backgroundStyle = BackgroundStyle.IMAGE) }
        }
    }
    val installedApps = remember(page) { if (page == "apps") app.apps.installedApps() else emptyList() }
    val themePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            val r = runCatching {
                val name = context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    if (c.moveToFirst() && i >= 0) c.getString(i) else null
                } ?: "tema"
                val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                val dir = app.themes.import(app.settings.current, bytes, name)
                val pack = app.themes.available(app.settings.current).firstOrNull { it.dir.name == dir }
                app.settings.update { st ->
                    val base = pack?.pack?.layout?.applyTo(st, pack.pack.name) ?: st
                    base.copy(themePack = dir, themeName = pack?.pack?.name ?: dir)
                }
                pack?.pack?.name ?: dir
            }
            Toast.makeText(context, r.fold({ "Tema \"$it\" importado y aplicado" }, { "No se pudo importar: ${it.message}" }), Toast.LENGTH_LONG).show()
        }
    }
    var folderCallback by remember { mutableStateOf<((String) -> Unit)?>(null) }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        val cb = folderCallback; folderCallback = null
        if (uri != null && cb != null) {
            val path = treeUriToPath(context, uri)
            if (path != null) cb(path) else Toast.makeText(context, "No se pudo leer esa carpeta. Prueba con otra unidad o escribe la ruta.", Toast.LENGTH_LONG).show()
        }
    }
    val ctx = PageCtx(app, s, lib, nav, context, scope, { bgPicker.launch("image/*") }, { pinPrompt = true }, installedApps, { themePicker.launch("*/*") },
        { cb -> folderCallback = cb; runCatching { folderPicker.launch(null) }.onFailure { Toast.makeText(context, "Esta caja no tiene navegador de carpetas: escribe la ruta.", Toast.LENGTH_LONG).show() } })

    val (title, items) = when (page) {
        "root" -> "Menú principal" to rootPage(ctx)
        "ui" -> "Interfaz" to uiPage(ctx)
        "theme" -> "Tema y aspecto" to themePage(ctx)
        "systems" -> "Sistemas" to systemsPage(ctx)
        "systemOrder" -> "Orden de sistemas" to systemOrderPage(ctx)
        "collections" -> "Colecciones" to collectionsPage(ctx)
        "emulators" -> "Emuladores" to emulatorsPage(ctx)
        "library" -> "Biblioteca y carpetas" to libraryPage(ctx)
        "apps" -> "Apps y juegos Android" to appsPage(ctx)
        "scraperSettings" -> "Opciones del scraper" to scraperPage(ctx)
        "controller" -> "Mandos y botones" to controllerPage(ctx)
        "sound" -> "Sonido" to soundPage(ctx)
        "screensaver" -> "Salvapantallas" to screensaverPage(ctx)
        "mode" -> "Modo de interfaz y control parental" to modePage(ctx)
        "android" -> "Sistema Android" to androidPage(ctx)
        "backup" -> "Copia de seguridad" to backupPage(ctx)
        "about" -> "Acerca de" to aboutPage(ctx)
        "retroarch" -> "RetroArch: Por defecto" to retroarchGlobalPage(ctx)
        "consoles" -> "Ajustes por consola" to consolesPage(ctx)
        "players" -> "Jugadores y mandos" to playersPage(ctx)
        "netplay" -> "Netplay (jugar en red)" to netplayPage(ctx)
        "bios" -> "Comprobar BIOS" to biosPage(ctx)
        "themeEditor" -> "Editor de tema" to themeEditorPage(ctx)
        "install" -> "Instalar emuladores" to installPage(ctx)
        "hotkeys" -> "Teclas rápidas (hotkeys)" to hotkeysPage(ctx)
        else -> if (page.startsWith("remap:")) "Remapear mando" to remapPage(ctx, page.removePrefix("remap:").toIntOrNull()?.coerceIn(1, 4) ?: 1)
        else if (page.startsWith("system:")) systemPageTitle(ctx, page.removePrefix("system:")) to systemPage(ctx, page.removePrefix("system:")) else
            "Ajustes" to rootPage(ctx)
    }
    SettingsList(title, items, onBack = { nav.popBackStack() })

    if (pinPrompt) PinOverlay(
        onResult = { pin ->
            pinPrompt = false
            if (s.uiPin.isBlank() || pin == s.uiPin) app.settings.update { it.copy(uiMode = UiMode.FULL) }
            else Toast.makeText(context, "PIN incorrecto", Toast.LENGTH_SHORT).show()
        },
        onDismiss = { pinPrompt = false },
    )
}

private fun rootPage(c: PageCtx): List<SettingItem> {
    if (c.s.uiMode != UiMode.FULL) return listOf(
        SettingItem.Info("Modo actual", c.s.uiMode.label),
        SettingItem.Action("Desbloquear ajustes", if (c.s.uiPin.isNotBlank()) "Pide el PIN" else null, Icons.Filled.LockOpen) { c.askPin() },
        SettingItem.Action("Acerca de", "Manual de Andro-EMU y versión", Icons.Filled.Info) { c.go("about") },
    )
    return listOf(
        SettingItem.Action("Scraper", "Descargar carátulas, capturas y descripciones", Icons.Filled.CloudDownload) { c.nav.navigate(Routes.SCRAPER) },
        SettingItem.Action("Interfaz", "Vistas, animaciones, reloj, ordenación…", Icons.Filled.ViewCarousel) { c.go("ui") },
        SettingItem.Action("Tema y aspecto", "Paletas, temas externos, fondo, letra", Icons.Filled.Palette) { c.go("theme") },
        SettingItem.Action("Sistemas visibles", "Qué consolas salen en el carrusel, y su orden", Icons.Filled.VideogameAsset) { c.go("systems") },
        SettingItem.Action("Colecciones", "Favoritos, recientes y propias", Icons.Filled.Collections) { c.go("collections") },
        SettingItem.Action("Emuladores", "Emulador por sistema y RetroArch", Icons.Filled.Gamepad) { c.go("emulators") },
        SettingItem.Action("Ajustes por consola", "Mando, proporción, resolución… de cada sistema", Icons.Filled.Tune) { c.go("consoles") },
        SettingItem.Action("RetroArch: Por defecto", "Lo que usan las consolas sin ajuste propio", Icons.Filled.Tune) { c.go("retroarch") },
        SettingItem.Action("Jugadores y mandos", "Asignar mando a cada jugador (J1–J8)", Icons.Filled.Gamepad) { c.go("players") },
        SettingItem.Action("Remapear botones del mando", "Todos los botones, por jugador (juegos de RetroArch)", Icons.Filled.Gamepad) { c.go("remap:1") },
        SettingItem.Action("Teclas rápidas (hotkeys)", "Home (o Select) + botón: salir, guardar, cargar, menú…", Icons.Filled.Keyboard) { c.go("hotkeys") },
        SettingItem.Action("Netplay (jugar en red)", "BOX anfitrión, laptops y celular", Icons.Filled.Wifi) { c.go("netplay") },
        SettingItem.Action("Instalar emuladores", "Qué falta por consola y enlaces oficiales", Icons.Filled.Download) { c.go("install") },
        SettingItem.Action("Comprobar BIOS", "Qué BIOS faltan y si son correctas (MD5)", Icons.Filled.Memory) { c.go("bios") },
        SettingItem.Action("Biblioteca y carpetas", "Carpetas de ROMs, escaneo y medios", Icons.Filled.Folder) { c.go("library") },
        SettingItem.Action("Apps y juegos Android", "Qué apps aparecen como sistema", Icons.Filled.Android) { c.go("apps") },
        SettingItem.Action("Botones de Andro-EMU", "Reasignar botones para moverse por los menús", Icons.Filled.Gamepad) { c.go("controller") },
        SettingItem.Action("Mandos Bluetooth", "Buscar, emparejar y ver mandos conectados", Icons.Filled.Bluetooth) { c.nav.navigate(Routes.BLUETOOTH) },
        SettingItem.Action("Sonido", icon = Icons.Filled.VolumeUp) { c.go("sound") },
        SettingItem.Action("Salvapantallas", icon = Icons.Filled.Wallpaper) { c.go("screensaver") },
        SettingItem.Action("Modo de interfaz y control parental", c.s.uiMode.label, Icons.Filled.Lock) { c.go("mode") },
        SettingItem.Action("Sistema Android", "Launcher por defecto, permisos", Icons.Filled.Home) { c.go("android") },
        SettingItem.Action("Copia de seguridad", "Exportar e importar ajustes", Icons.Filled.Backup) { c.go("backup") },
        SettingItem.Action("Reescanear biblioteca", c.lib.lastScanMessage, Icons.Filled.Refresh) { c.scope.launch { c.app.library.rescan() } },
        SettingItem.Action("Acerca de", "Manual de Andro-EMU y versión", Icons.Filled.Info) { c.go("about") },
    )
}

private fun uiPage(c: PageCtx): List<SettingItem> = with(c) {
    listOf(
        SettingItem.Header("Vistas"),
        choice("Vista de sistemas", s.systemViewStyle, SystemViewStyle.entries, { it.label }) { v -> set { it.copy(systemViewStyle = v) } },
        choice("Vista de juegos (por defecto)", s.gameViewStyle, GameViewStyle.entries, { it.label }, "Cada sistema puede tener la suya desde Opciones") { v ->
            set { it.copy(gameViewStyle = v) }
        },
        SettingItem.Slider("Columnas de la cuadrícula", s.gridColumns.toFloat(), 2f, 10f, 1f) { v -> set { it.copy(gridColumns = v.toInt()) } },
        choice("Forma de las carátulas", s.coverAspect, CoverAspect.entries, { it.label }) { v -> set { it.copy(coverAspect = v) } },
        choice("Tamaño de las filas", s.listDensity, ListDensity.entries, { it.label }) { v -> set { it.copy(listDensity = v) } },
        choice("Pantalla al arrancar", s.startupView, StartupView.entries, { it.label }) { v -> set { it.copy(startupView = v) } },

        SettingItem.Header("Animaciones"),
        SettingItem.Toggle("Animaciones", s.animations) { v -> set { it.copy(animations = v) } },
        choice("Transición entre pantallas", s.transitionStyle, TransitionStyle.entries, { it.label }) { v -> set { it.copy(transitionStyle = v) } },
        SettingItem.Slider("Velocidad de animación", s.animationSpeed, 0.5f, 3f, 0.25f, { "x%.2f".format(it) }) { v -> set { it.copy(animationSpeed = v) } },
        SettingItem.Slider("Zoom al enfocar", s.focusScale, 1f, 1.2f, 0.02f, { "x%.2f".format(it) }) { v -> set { it.copy(focusScale = v) } },
        SettingItem.Toggle("Desplazar títulos largos", s.marqueeLongTitles) { v -> set { it.copy(marqueeLongTitles = v) } },
        SettingItem.Toggle("Animación al lanzar juego", s.launchAnimation) { v -> set { it.copy(launchAnimation = v) } },

        SettingItem.Header("Información en pantalla"),
        SettingItem.Toggle("Mostrar reloj", s.showClock) { v -> set { it.copy(showClock = v) } },
        SettingItem.Toggle("Reloj de 24 horas", s.clock24h) { v -> set { it.copy(clock24h = v) } },
        SettingItem.Toggle("Mostrar batería", s.showBattery) { v -> set { it.copy(showBattery = v) } },
        SettingItem.Toggle("Número de juegos", s.showGameCount) { v -> set { it.copy(showGameCount = v) } },
        SettingItem.Toggle("Información del sistema", s.showSystemInfo) { v -> set { it.copy(showSystemInfo = v) } },
        SettingItem.Toggle("Descripciones de juegos", s.showDescriptions) { v -> set { it.copy(showDescriptions = v) } },
        SettingItem.Toggle("Estrella de favorito", s.showFavoriteBadge) { v -> set { it.copy(showFavoriteBadge = v) } },
        SettingItem.Toggle("Valoración con estrellas", s.showRatingStars) { v -> set { it.copy(showRatingStars = v) } },
        SettingItem.Toggle("Barra de ayuda de botones", s.showHelpBar) { v -> set { it.copy(showHelpBar = v) } },
        SettingItem.Toggle("Letra gigante al desplazarse", s.showScrollLetter) { v -> set { it.copy(showScrollLetter = v) } },
        SettingItem.Toggle("Botones táctiles", s.enableTouchButtons, "Iconos de menú/búsqueda para pantallas táctiles") { v -> set { it.copy(enableTouchButtons = v) } },

        SettingItem.Header("Ordenación y filtros"),
        choice("Orden por defecto", s.defaultSort, SortOrder.entries, { it.label }) { v -> set { it.copy(defaultSort = v) } },
        SettingItem.Toggle("Favoritos primero", s.favoritesFirst) { v -> set { it.copy(favoritesFirst = v) } },
        SettingItem.Toggle("Ignorar artículos al ordenar", s.ignoreArticles, "\"The\", \"El\", \"La\"…") { v -> set { it.copy(ignoreArticles = v) } },
        SettingItem.TextValue("Artículos a ignorar", s.articles.joinToString(", ")) { v ->
            set { it.copy(articles = v.split(',').map { a -> a.trim().lowercase() }.filter { a -> a.isNotEmpty() }) }
        },
        SettingItem.Toggle("Mostrar juegos ocultos", s.showHiddenGames) { v -> set { it.copy(showHiddenGames = v) } },
        SettingItem.Toggle("Mostrar solo favoritos", s.showOnlyFavorites) { v -> set { it.copy(showOnlyFavorites = v) } },
        SettingItem.Toggle("Mostrar solo juegos scrapeados", s.showOnlyScraped) { v -> set { it.copy(showOnlyScraped = v) } },
        SettingItem.Action("Borrar orden y vista por sistema", "Vuelve a usar los valores por defecto en todos") {
            set { it.copy(perSystemSort = emptyMap(), perSystemGameView = emptyMap()) }; toast("Listo")
        },

        SettingItem.Header("Pantalla"),
        SettingItem.Toggle("Pantalla completa (ocultar barras)", s.immersiveMode) { v -> set { it.copy(immersiveMode = v) } },
        SettingItem.Toggle("Mantener pantalla encendida", s.keepScreenOn) { v -> set { it.copy(keepScreenOn = v) } },
    )
}

private fun themePage(c: PageCtx): List<SettingItem> = with(c) {
    val packs = app.themes.available(s)
    val builtIn = com.androemu.launcher.ui.theme.BuiltInThemes.all
    val current = if (s.themePack.isNotBlank()) "pack:${s.themePack}" else builtIn.firstOrNull { it.first == s.themeName }?.let { "builtin:${it.first}" } ?: "custom"
    val options = builtIn.map { "builtin:${it.first}" to it.first } +
        packs.map { "pack:${it.dir.name}" to "${it.pack.name} (guardado)" } +
        (if (current == "custom") listOf("custom" to "${s.themeName} (modificado)") else emptyList())
    listOf(
        SettingItem.Header("Temas completos"),
        SettingItem.Choice("Tema", current, options, "Cambia colores, vista de juegos, tamaños y letra") { v ->
            when {
                v.startsWith("builtin:") -> builtIn.firstOrNull { "builtin:${it.first}" == v }?.let { (n, l) -> set { l.applyTo(it, n).copy(themePack = "") } }
                v.startsWith("pack:") -> packs.firstOrNull { "pack:${it.dir.name}" == v }?.let { lp ->
                    set { st -> (lp.pack.layout?.applyTo(st, lp.pack.name) ?: st.copy(themeName = lp.pack.name)).copy(themePack = lp.dir.name) }
                }
            }
        },
        SettingItem.Action("Editor de tema", "Modifica todo y guárdalo o expórtalo") { go("themeEditor") },
        SettingItem.Action("Importar tema", "Desde un .zip o theme.json") { pickThemeFile() },
        SettingItem.Header("Colores"),
        SettingItem.Choice("Paleta", s.themeId, Palettes.all.map { it.id to it.name }) { v -> set { it.copy(themeId = v) } },
        SettingItem.Choice(
            "Tema externo", s.themePack, listOf("" to "Ninguno") + packs.map { it.dir.name to it.pack.name },
            "Carpetas en ${s.configDir}/themes con un theme.json",
        ) { v -> set { it.copy(themePack = v) } },
        SettingItem.TextValue("Color de acento propio", s.accentOverride, "Formato #RRGGBB. Vacío = el de la paleta") { v -> set { it.copy(accentOverride = v) } },
        SettingItem.Slider("Tamaño de letra", s.fontScale, 0.7f, 1.6f, 0.05f, { "x%.2f".format(it) }) { v -> set { it.copy(fontScale = v) } },
        SettingItem.Slider("Redondeo de esquinas", s.cornerRadius.toFloat(), 0f, 32f, 2f) { v -> set { it.copy(cornerRadius = v.toInt()) } },
        SettingItem.Header("Fondo"),
        choice("Estilo de fondo", s.backgroundStyle, BackgroundStyle.entries, { it.label }) { v -> set { it.copy(backgroundStyle = v) } },
        SettingItem.Action("Elegir imagen de fondo", s.backgroundImage.ifBlank { null }?.let { File(it).name }) { pickBackground() },
        SettingItem.Slider("Oscurecer fondo", s.backgroundDim, 0f, 0.95f, 0.05f, { "${(it * 100).toInt()}%" }) { v -> set { it.copy(backgroundDim = v) } },
        SettingItem.Action("Restablecer aspecto", "Vuelve a la paleta y fondo originales") {
            set { it.copy(themeId = "neon", themePack = "", accentOverride = "", fontScale = 1f, cornerRadius = 14, backgroundStyle = BackgroundStyle.GRADIENT, backgroundImage = "") }
        },
    )
}

private fun systemsPage(c: PageCtx): List<SettingItem> = with(c) {
    val orderOptions = listOf("builtin" to "Predeterminado", "name" to "Nombre", "manufacturer" to "Fabricante", "year" to "Año", "custom" to "Personalizado")
    buildList {
        add(SettingItem.Choice("Ordenar sistemas por", s.sortSystemsBy, orderOptions) { v -> set { it.copy(sortSystemsBy = v) } })
        add(SettingItem.Action("Orden personalizado…", "Mueve los sistemas a tu gusto") { set { it.copy(sortSystemsBy = "custom") }; go("systemOrder") })
        add(SettingItem.Toggle("Ocultar sistemas sin juegos", s.hideEmptySystems) { v -> set { it.copy(hideEmptySystems = v) } })
        add(choice("Colecciones en el carrusel", s.collectionsPosition, CollectionsPosition.entries, { it.label }) { v -> set { it.copy(collectionsPosition = v) } })
        add(SettingItem.Header("Visibles"))
        lib.systems.forEach { sys ->
            val n = lib.games[sys.id]?.size ?: 0
            add(SettingItem.Toggle("${sys.name}", sys.id !in s.hiddenSystems, "${sys.manufacturer} · $n juegos · carpetas: ${sys.folders.joinToString()}") { v ->
                set { it.copy(hiddenSystems = if (v) it.hiddenSystems - sys.id else it.hiddenSystems + sys.id) }
            })
        }
    }
}

private fun systemOrderPage(c: PageCtx): List<SettingItem> = with(c) {
    val ids = lib.systems.map { it.id }
    val order = (s.systemOrder.filter { it in ids } + ids.filter { it !in s.systemOrder })
    buildList {
        add(SettingItem.Info("Pulsa un sistema para subirlo un puesto", ""))
        order.forEachIndexed { i, id ->
            val sys = lib.system(id) ?: return@forEachIndexed
            add(SettingItem.Action("${i + 1}. ${sys.name}", detail = if (i > 0) "Subir" else null) {
                if (i > 0) {
                    val m = order.toMutableList(); m.removeAt(i); m.add(i - 1, id)
                    set { it.copy(systemOrder = m, sortSystemsBy = "custom") }
                }
            })
        }
        add(SettingItem.Action("Restablecer orden") { set { it.copy(systemOrder = emptyList()) } })
    }
}

private fun collectionsPage(c: PageCtx): List<SettingItem> = with(c) {
    buildList {
        add(SettingItem.Header("Automáticas"))
        add(SettingItem.Toggle("Favoritos", s.showFavoritesCollection) { v -> set { it.copy(showFavoritesCollection = v) } })
        add(SettingItem.Toggle("Jugados recientemente", s.showRecentCollection) { v -> set { it.copy(showRecentCollection = v) } })
        add(SettingItem.Slider("Máximo de recientes", s.recentLimit.toFloat(), 10f, 200f, 10f) { v -> set { it.copy(recentLimit = v.toInt()) } })
        add(SettingItem.Toggle("Todos los juegos", s.showAllGamesCollection) { v -> set { it.copy(showAllGamesCollection = v) } })
        add(SettingItem.Toggle("Más jugados", s.showMostPlayedCollection) { v -> set { it.copy(showMostPlayedCollection = v) } })
        add(SettingItem.Toggle("Sin jugar", s.showNeverPlayedCollection) { v -> set { it.copy(showNeverPlayedCollection = v) } })
        add(choice("Posición en el carrusel", s.collectionsPosition, CollectionsPosition.entries, { it.label }) { v -> set { it.copy(collectionsPosition = v) } })
        add(SettingItem.Header("Propias"))
        add(SettingItem.Action("Crear colección") { app.library.createCollection("Colección ${lib.collections.size + 1}") })
        lib.collections.forEach { col ->
            add(SettingItem.TextValue("Nombre (${col.gameIds.size} juegos)", col.name) { v ->
                if (v.isNotBlank()) app.library.renameCollection(col.id, v)
            })
            add(SettingItem.Action("Borrar \"${col.name}\"") { app.library.deleteCollection(col.id) })
        }
    }
}

private fun emulatorsPage(c: PageCtx): List<SettingItem> = with(c) {
    buildList {
        add(SettingItem.Header("Prioridad"))
        add(SettingItem.Toggle(
            "Usar RetroArch", s.useRetroArch,
            "En «Automático» siempre se usa primero el emulador suelto instalado. Apágalo para no usar RetroArch nunca.",
        ) { v -> set { it.copy(useRetroArch = v) } })
        if (s.useRetroArch) {
            add(SettingItem.Header("Consolas que puede emular RetroArch"))
            lib.systems.filter { it.retroarchCores.isNotEmpty() }.forEach { sys ->
                add(SettingItem.Toggle(sys.name, sys.id in s.retroarchSystems, "Solo como respaldo si no hay emulador suelto instalado") { v ->
                    set { it.copy(retroarchSystems = if (v) it.retroarchSystems + sys.id else it.retroarchSystems - sys.id) }
                })
            }
        }
        add(SettingItem.Toggle(
            "Usar el enlace de almacenamiento de Android (avanzado)", s.romUriViaSaf,
            "Déjalo apagado. Por defecto Andro-EMU pasa los juegos con su propio enlace, que funciona con discos USB/SATA. Actívalo solo si un emulador no abre los juegos así.",
        ) { v -> set { it.copy(romUriViaSaf = v) } })
        add(SettingItem.Header("RetroArch"))
        add(SettingItem.Choice("Paquete de RetroArch", s.retroarchPackage, BuiltInEmulators.retroarchPackages.map { it to it }) { v -> set { it.copy(retroarchPackage = v) } })
        add(SettingItem.Toggle("Confirmar antes de lanzar", s.confirmLaunch) { v -> set { it.copy(confirmLaunch = v) } })
        add(SettingItem.Toggle("Contar partidas y última vez jugado", s.trackPlayStats) { v -> set { it.copy(trackPlayStats = v) } })
        add(SettingItem.Toggle("Vibrar al lanzar", s.vibrateOnLaunch) { v -> set { it.copy(vibrateOnLaunch = v) } })
        add(SettingItem.Info("Emuladores propios", "${lib.customEmulators.size} en custom_emulators.json"))
        add(SettingItem.Header("Emulador por sistema"))
        lib.systems.filter { it.kind == SystemKind.ROMS && (lib.games[it.id]?.isNotEmpty() == true || it.id in s.systemEmulator) }.forEach { sys ->
            val options = BuiltInEmulators.forSystem(sys, lib.customEmulators, s.retroarchAllowed(sys.id))
            val labels = listOf<Pair<String?, String>>(null to "Automático") + options.map { e ->
                e.id to (e.name + if (app.launcher.isInstalled(e, s)) " ✓" else "")
            }
            add(SettingItem.Choice(sys.name, s.systemEmulator[sys.id], labels, "✓ = instalado") { v ->
                set { it.copy(systemEmulator = if (v == null) it.systemEmulator - sys.id else it.systemEmulator + (sys.id to v)) }
            })
        }
        if (lib.games.values.all { it.isEmpty() }) add(SettingItem.Info("Sin sistemas con juegos todavía", "Escanea primero"))
    }
}

private fun libraryPage(c: PageCtx): List<SettingItem> = with(c) {
    val volumes = StorageVolumes.mounted(context)
    listOf(
        SettingItem.Header("Carpetas"),
        SettingItem.Action("Añadir carpeta de ROMs…", "Elegir con el navegador de carpetas") {
            pickFolder { p -> set { it.copy(romRoots = (it.romRoots + p).distinct()) }; toast("Añadida: $p. Reescanea para ver los juegos.") }
        },
        SettingItem.Action("Elegir carpeta de medios…", s.mediaDir.ifBlank { "Carpeta privada de la app" }) {
            pickFolder { p -> set { it.copy(mediaDir = p) }; toast("Medios en: $p. Dentro van <sistema>/covers, videos, wheel… Reescanea para aplicarlos.") }
        },
        SettingItem.Action("Elegir carpeta de configuración…", s.configDir) {
            pickFolder { p -> set { it.copy(configDir = p) }; toast("Configuración en: $p") }
        },
        SettingItem.Action("Abrir la carpeta de Andro-EMU", "Ver dónde está: ${s.configDir}", Icons.Filled.Folder) {
            com.androemu.launcher.ui.components.FolderOpener.open(context, java.io.File(s.configDir))
        },
        SettingItem.Action("Abrir la carpeta de DATs", "Aquí se pegan los .dat: ${com.androemu.launcher.scrape.RomIdentifier.datDir(s).absolutePath}", Icons.Filled.Folder) {
            com.androemu.launcher.ui.components.FolderOpener.open(context, com.androemu.launcher.scrape.RomIdentifier.datDir(s))
        },
        SettingItem.TextValue("Carpetas de ROMs", s.romRoots.joinToString(";"), "Separa varias con ;  Cada una contiene subcarpetas por sistema (snes, psx…)") { v ->
            set { it.copy(romRoots = v.split(';').map { r -> r.trim().trimEnd('/') }.filter { r -> r.isNotEmpty() }) }
        },
        SettingItem.TextValue("Carpeta de configuración", s.configDir, "Temas, custom_systems.json, custom_emulators.json") { v -> set { it.copy(configDir = v.trimEnd('/')) } },
        SettingItem.TextValue("Carpeta de medios", s.mediaDir, "Vacío = carpeta privada de la app") { v -> set { it.copy(mediaDir = v.trimEnd('/')) } },
        SettingItem.Action("Crear carpetas de sistemas", "Crea una subcarpeta por sistema en la primera carpeta de ROMs") {
            val root = s.romRoots.firstOrNull()?.let(::File)
            if (root == null) toast("Configura primero una carpeta de ROMs") else {
                val made = lib.systems.filter { it.kind == SystemKind.ROMS }.count { sys -> File(root, sys.folders.first()).let { f -> !f.exists() && f.mkdirs() } }
                File(s.configDir, "themes").mkdirs()
                toast(if (made > 0) "Creadas $made carpetas en ${root.path}" else "No se creó ninguna (¿ya existen o falta permiso?)")
            }
        },
        SettingItem.Header("Pendrive, SD y discos externos"),
        SettingItem.Toggle("Detectar unidades automáticamente", s.autoDetectExternal, "Busca juegos en cualquier SD, pendrive o disco USB/SATA conectado") { v -> set { it.copy(autoDetectExternal = v) } },
        SettingItem.TextValue("Carpetas de juegos en la unidad", s.externalRomFolderNames.joinToString(", "), "Se buscan en la raíz de cada unidad. Ej.: ROMs, Juegos") { v ->
            set { it.copy(externalRomFolderNames = v.split(',').map { f -> f.trim() }.filter { f -> f.isNotEmpty() }) }
        },
        SettingItem.Toggle("Carpetas de sistema en la raíz", s.scanExternalRoot, "Ej.: <unidad>/psx, <unidad>/ps2 sin carpeta ROMs") { v -> set { it.copy(scanExternalRoot = v) } },
        SettingItem.Toggle("Reescanear al conectar o quitar", s.rescanOnMount) { v -> set { it.copy(rescanOnMount = v) } },
        SettingItem.Toggle("Recordar juegos de unidades quitadas", s.keepOfflineGames, "Conserva favoritos, datos y partidas hasta que vuelvas a conectarla") { v -> set { it.copy(keepOfflineGames = v) } },
        SettingItem.Toggle("Mostrar juegos de unidades quitadas", s.showOfflineGames) { v -> set { it.copy(showOfflineGames = v) } },
        *volumes.map { v ->
            val roots = StorageVolumes.externalRomRoots(context, s).filter { r -> r.startsWith(v.path) }
            SettingItem.Action(
                (if (v.primary) "Interna: " else "Unidad: ") + v.label, v.path +
                    if (roots.isNotEmpty()) " · juegos en " + roots.joinToString { r -> r.removePrefix(v.path).ifEmpty { "/" } } else "",
                detail = if (v.path in s.romRoots) "Añadida" else "Añadir a mano",
            ) {
                if (v.path !in s.romRoots) { set { it.copy(romRoots = it.romRoots + v.path) }; toast("Añadida ${v.path}. Reescanea para ver sus juegos.") }
            }
        }.toTypedArray(),
        SettingItem.Header("Escaneo"),
        SettingItem.Toggle("Escanear al iniciar", s.scanOnStartup) { v -> set { it.copy(scanOnStartup = v) } },
        SettingItem.Toggle("Buscar en subcarpetas", s.scanSubfolders) { v -> set { it.copy(scanSubfolders = v) } },
        SettingItem.Slider("Profundidad máxima", s.maxScanDepth.toFloat(), 0f, 8f, 1f) { v -> set { it.copy(maxScanDepth = v.toInt()) } },
        SettingItem.Toggle("Incluir archivos ocultos", s.scanHiddenFiles) { v -> set { it.copy(scanHiddenFiles = v) } },
        SettingItem.Toggle("Ocultar discos de juegos multidisco", s.hideMultiDiscFiles, "Oculta lo que ya incluye un .m3u o .cue") { v -> set { it.copy(hideMultiDiscFiles = v) } },
        SettingItem.Toggle("Imágenes y vídeos locales por nombre", s.useLocalArt, "juego.png / juego.mp4 junto al ROM, carpetas covers, screenshots, wheel, marquees, fanart, videos (también dentro de media/) y <config>/media/<sistema>/<tipo>/. Se aplica al reescanear.") { v -> set { it.copy(useLocalArt = v) } },
        SettingItem.TextValue("Carpetas ignoradas", s.ignoredFolders.joinToString(", ")) { v ->
            set { it.copy(ignoredFolders = v.split(',').map { f -> f.trim() }.filter { f -> f.isNotEmpty() }) }
        },
        SettingItem.Action("Reescanear ahora", lib.lastScanMessage) { scope.launch { app.library.rescan(); toast(app.library.state.value.lastScanMessage) } },
        SettingItem.Header("Mantenimiento"),
        SettingItem.Action("Borrar datos scrapeados", "Quita descripciones y medios de todos los juegos") { app.library.clearScrapedData(); toast("Datos borrados") },
    )
}

private fun appsPage(c: PageCtx): List<SettingItem> = with(c) {
    val installed = installedApps
    fun visible(pkg: String, isGame: Boolean): Boolean = pkg !in s.hiddenApps && when (s.androidAppsMode) {
        AndroidAppsMode.GAMES_ONLY -> isGame || pkg in s.selectedApps
        AndroidAppsMode.ALL -> true
        AndroidAppsMode.SELECTED -> pkg in s.selectedApps
    }
    fun refresh() = scope.launch { app.library.refreshApps() }
    buildList {
        add(SettingItem.Toggle("Mostrar sistema Android", s.showAndroidSystem) { v -> set { it.copy(showAndroidSystem = v) }; scope.launch { app.library.rescan() } })
        add(choice("Qué apps mostrar", s.androidAppsMode, AndroidAppsMode.entries, { it.label }) { v -> set { it.copy(androidAppsMode = v) }; refresh() })
        add(SettingItem.Toggle("Usar icono si no hay carátula", s.useAppIconAsFallback) { v -> set { it.copy(useAppIconAsFallback = v) } })
        add(SettingItem.Action("Scrapear carátulas de apps", "Fuente: ${s.appScraperSource.label}") { nav.navigate(Routes.scraper(com.androemu.launcher.model.ANDROID_SYSTEM_ID)) })
        add(SettingItem.Header("Apps instaladas (${installed.size})"))
        installed.forEach { a ->
            add(SettingItem.Toggle(a.label, visible(a.packageName, a.isGame), a.packageName + if (a.isGame) " · juego" else "") { v ->
                set {
                    if (v) it.copy(selectedApps = it.selectedApps + a.packageName, hiddenApps = it.hiddenApps - a.packageName)
                    else it.copy(selectedApps = it.selectedApps - a.packageName, hiddenApps = it.hiddenApps + a.packageName)
                }
                refresh()
            })
        }
    }
}

private fun scraperPage(c: PageCtx): List<SettingItem> = with(c) {
    buildList {
        add(SettingItem.Header("Fuentes"))
        add(choice("Fuente para ROMs", s.scraperSource, ScraperSource.entries, { it.label }) { v -> set { it.copy(scraperSource = v) } })
        add(choice("Fuente para apps Android", s.appScraperSource, AppScraperSource.entries, { it.label }) { v -> set { it.copy(appScraperSource = v) } })
        // Enlaces para crear cuentas y pedir claves (si la caja no tiene navegador, la dirección queda a la vista).
        fun link(title: String, url: String) = SettingItem.Action(title, url) {
            open(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
        }
        add(SettingItem.Header("ScreenScraper"))
        add(link("Crear cuenta de usuario", "https://www.screenscraper.fr/membreinscription.php"))
        add(link("Pedir Dev ID (foro, sección desarrolladores)", "https://www.screenscraper.fr/forumsujets.php?frub=12&numpage=0"))
        add(SettingItem.TextValue("Usuario", s.ssUser) { v -> set { it.copy(ssUser = v) } })
        add(SettingItem.TextValue("Contraseña", s.ssPassword, password = true) { v -> set { it.copy(ssPassword = v) } })
        add(SettingItem.TextValue("Dev ID", s.ssDevId, "Credenciales de desarrollador (se piden en el foro de ScreenScraper)") { v -> set { it.copy(ssDevId = v) } })
        add(SettingItem.TextValue("Dev password", s.ssDevPassword, password = true) { v -> set { it.copy(ssDevPassword = v) } })
        add(SettingItem.Header("Identificar y renombrar juegos (DAT)"))
        add(SettingItem.Action("Abrir la carpeta de DATs", com.androemu.launcher.scrape.RomIdentifier.datDir(s).absolutePath, Icons.Filled.Folder) {
            com.androemu.launcher.ui.components.FolderOpener.open(context, com.androemu.launcher.scrape.RomIdentifier.datDir(s))
        })
        add(SettingItem.Action("Abrir la carpeta de Andro-EMU", s.configDir, Icons.Filled.Folder) {
            com.androemu.launcher.ui.components.FolderOpener.open(context, java.io.File(s.configDir))
        })
        add(link("DATs de cartuchos (No-Intro, paquete diario)", "https://datomatic.no-intro.org/index.php?page=download&s=64"))
        add(link("DATs de discos (Redump)", "http://redump.org/downloads/"))
        add(SettingItem.Header("Otras claves"))
        add(link("SteamGridDB: obtener API key (al instante)", "https://www.steamgriddb.com/profile/preferences/api"))
        add(link("IGDB: crear app en Twitch (Client ID y Secret)", "https://dev.twitch.tv/console/apps"))
        add(link("TheGamesDB: pedir API key (foro)", "https://forums.thegamesdb.net/viewforum.php?f=10"))
        add(SettingItem.TextValue("TheGamesDB API key", s.tgdbApiKey, password = true) { v -> set { it.copy(tgdbApiKey = v) } })
        add(SettingItem.TextValue("SteamGridDB API key", s.sgdbApiKey, "steamgriddb.com › Preferencias › API", password = true) { v -> set { it.copy(sgdbApiKey = v) } })
        add(SettingItem.Choice("Formato de carátula SteamGridDB", s.sgdbGridStyle, listOf("600x900" to "Vertical 600×900", "342x482" to "Vertical 342×482", "920x430" to "Horizontal 920×430", "460x215" to "Horizontal 460×215", "1024x1024" to "Cuadrada")) { v ->
            set { it.copy(sgdbGridStyle = v) }
        })
        add(SettingItem.TextValue("IGDB Client ID", s.igdbClientId, "Credenciales de una app en dev.twitch.tv") { v -> set { it.copy(igdbClientId = v) } })
        add(SettingItem.TextValue("IGDB Client Secret", s.igdbClientSecret, password = true) { v -> set { it.copy(igdbClientSecret = v) } })
        add(SettingItem.Header("Medios a descargar"))
        MediaType.entries.forEach { t ->
            add(SettingItem.Toggle(t.label, t in s.scrapeMedia) { v -> set { it.copy(scrapeMedia = if (v) it.scrapeMedia + t else it.scrapeMedia - t) } })
        }
        add(SettingItem.Header("Metadatos"))
        add(SettingItem.Toggle("Nombre", s.scrapeName) { v -> set { it.copy(scrapeName = v) } })
        add(SettingItem.Toggle("Descripción", s.scrapeDescription) { v -> set { it.copy(scrapeDescription = v) } })
        add(SettingItem.Toggle("Valoración", s.scrapeRating) { v -> set { it.copy(scrapeRating = v) } })
        add(SettingItem.Toggle("Fecha de lanzamiento", s.scrapeReleaseDate) { v -> set { it.copy(scrapeReleaseDate = v) } })
        add(SettingItem.Toggle("Desarrollador", s.scrapeDeveloper) { v -> set { it.copy(scrapeDeveloper = v) } })
        add(SettingItem.Toggle("Editor", s.scrapePublisher) { v -> set { it.copy(scrapePublisher = v) } })
        add(SettingItem.Toggle("Género", s.scrapeGenre) { v -> set { it.copy(scrapeGenre = v) } })
        add(SettingItem.Toggle("Jugadores", s.scrapePlayers) { v -> set { it.copy(scrapePlayers = v) } })
        add(SettingItem.Header("Comportamiento"))
        add(SettingItem.Toggle("Solo juegos sin datos", s.scrapeOnlyMissing) { v -> set { it.copy(scrapeOnlyMissing = v) } })
        add(SettingItem.Toggle("Sobrescribir medios existentes", s.overwriteMedia) { v -> set { it.copy(overwriteMedia = v) } })
        add(SettingItem.Toggle("Sobrescribir metadatos", s.overwriteMetadata, "Los campos editados a mano nunca se sobrescriben") { v -> set { it.copy(overwriteMetadata = v) } })
        add(SettingItem.TextValue("Prioridad de regiones", s.scrapeRegions, "Códigos separados por comas: eu, us, wor, jp, ss, fr, de, sp…") { v -> set { it.copy(scrapeRegions = v) } })
        add(SettingItem.Choice("Idioma", s.scrapeLanguage, listOf("es" to "Español", "en" to "Inglés", "fr" to "Francés", "de" to "Alemán", "it" to "Italiano", "pt" to "Portugués", "ja" to "Japonés")) { v ->
            set { it.copy(scrapeLanguage = v) }
        })
        add(SettingItem.Toggle("Identificar por hash (CRC/MD5)", s.scrapeUseHash, "Más preciso, más lento con archivos grandes") { v -> set { it.copy(scrapeUseHash = v) } })
        add(SettingItem.Slider("Tamaño máximo para hash", s.scrapeMaxHashMb.toFloat(), 8f, 1024f, 8f, { "${it.toInt()} MB" }) { v -> set { it.copy(scrapeMaxHashMb = v.toInt()) } })
        add(SettingItem.Slider("Hilos simultáneos", s.scrapeThreads.toFloat(), 1f, 4f, 1f) { v -> set { it.copy(scrapeThreads = v.toInt()) } })
        add(SettingItem.Slider("Pausa entre peticiones", s.scrapeDelayMs.toFloat(), 0f, 3000f, 100f, { "${it.toInt()} ms" }) { v -> set { it.copy(scrapeDelayMs = v.toInt()) } })
        add(SettingItem.Slider("Reintentos", s.scrapeRetries.toFloat(), 0f, 5f, 1f) { v -> set { it.copy(scrapeRetries = v.toInt()) } })
        add(SettingItem.Toggle("Solo con Wi-Fi", s.scrapeOnlyWifi) { v -> set { it.copy(scrapeOnlyWifi = v) } })
    }
}

private fun controllerPage(c: PageCtx): List<SettingItem> = with(c) {
    listOf(
        SettingItem.Action("Emparejar mandos Bluetooth", "Buscar y conectar mandos sin salir de Andro-EMU", Icons.Filled.Bluetooth) { nav.navigate(Routes.BLUETOOTH) },
        SettingItem.Action("Reasignar botones", "Elige qué botón hace cada acción", Icons.Filled.Gamepad) { nav.navigate(Routes.CONTROLLER) },
        SettingItem.Toggle("Intercambiar A y B", s.swapAcceptBack, "Distribución estilo Nintendo (A a la derecha confirma)") { v -> set { it.copy(swapAcceptBack = v) } },
        SettingItem.Toggle("L1/R1: recorrido rápido de uno en uno", s.fastScrollOneByOne, "Mantén L1/R1 para bajar o subir por la lista mucho más rápido que con las flechas. Apagado: salta de varios en varios.") { v -> set { it.copy(fastScrollOneByOne = v) } },
        SettingItem.Slider("Velocidad del recorrido rápido", s.fastScrollIntervalMs.toFloat(), 15f, 120f, 5f, { "${(1000 / it).toInt()} juegos/s" }) { v -> set { it.copy(fastScrollIntervalMs = v.toInt()) } },
        SettingItem.Slider("Salto con L/R (juegos)", s.fastScrollStep.toFloat(), 5f, 50f, 5f) { v -> set { it.copy(fastScrollStep = v.toInt()) } },
        SettingItem.Toggle("L2/R2 cambian de consola", s.l2r2SwitchSystem, "En la lista de juegos pasa a la consola anterior/siguiente. Apagado: saltan a la letra anterior/siguiente.") { v -> set { it.copy(l2r2SwitchSystem = v) } },
        SettingItem.Action("Restablecer botones") { set { it.copy(keyMap = emptyMap(), swapAcceptBack = false) }; toast("Botones restablecidos") },
    )
}

private fun soundPage(c: PageCtx): List<SettingItem> = with(c) {
    listOf(
        SettingItem.Toggle("Sonidos de navegación", s.navSounds) { v -> set { it.copy(navSounds = v) } },
        SettingItem.Slider("Volumen", s.navSoundVolume.toFloat(), 0f, 100f, 5f, { "${it.toInt()}%" }) { v -> set { it.copy(navSoundVolume = v.toInt()) } },
        SettingItem.Toggle("Sonido de cada consola", s.consoleSounds, "Melodía propia de cada consola en el carrusel de mandos") { v -> set { it.copy(consoleSounds = v) } },
        SettingItem.Slider("Volumen de las consolas", s.consoleSoundVolume.toFloat(), 0f, 100f, 5f, { "${it.toInt()}%" }) { v -> set { it.copy(consoleSoundVolume = v.toInt()) } },
        SettingItem.Info("Sonidos e imágenes propias", "Pon <id>.ogg/.mp3/.wav (sonido) o <id>.png (imagen del mando) / <id>-consola.png (imagen de la consola) en ${s.configDir}/media/systems/. Ej.: psx.png, snes.ogg"),
    )
}

private fun screensaverPage(c: PageCtx): List<SettingItem> = with(c) {
    listOf(
        SettingItem.Toggle("Activar salvapantallas", s.screensaverEnabled) { v -> set { it.copy(screensaverEnabled = v) } },
        SettingItem.Slider("Esperar", s.screensaverMinutes.toFloat(), 1f, 60f, 1f, { "${it.toInt()} min" }) { v -> set { it.copy(screensaverMinutes = v.toInt()) } },
        choice("Tipo", s.screensaverType, ScreensaverType.entries, { it.label }) { v -> set { it.copy(screensaverType = v) } },
        SettingItem.Slider("Cambiar imagen cada", s.screensaverInterval.toFloat(), 3f, 60f, 1f, { "${it.toInt()} s" }) { v -> set { it.copy(screensaverInterval = v.toInt()) } },
        SettingItem.Toggle("Solo favoritos", s.screensaverFavoritesOnly) { v -> set { it.copy(screensaverFavoritesOnly = v) } },
        SettingItem.Toggle("Mostrar nombre y sistema", s.screensaverShowInfo) { v -> set { it.copy(screensaverShowInfo = v) } },
        SettingItem.Action("Probar ahora") { com.androemu.launcher.ActivityEvents.lastInteraction.value = 0L },
    )
}

private fun modePage(c: PageCtx): List<SettingItem> = with(c) {
    listOf(
        choice("Modo de interfaz", s.uiMode, UiMode.entries, { it.label }, "Kiosco e Infantil ocultan los ajustes y la edición") { v -> set { it.copy(uiMode = v) } },
        SettingItem.TextValue("PIN para desbloquear", s.uiPin, "Vacío = sin PIN", password = true, numeric = true) { v -> set { it.copy(uiPin = v) } },
        SettingItem.Info("Juegos marcados para niños", "${lib.allGames().count { it.kidGame }}"),
        SettingItem.Info("Consejo", "Marca juegos desde Opciones › Marcar apto para niños"),
    )
}

private fun androidPage(c: PageCtx): List<SettingItem> = with(c) {
    listOf(
        SettingItem.Action("Usar Andro-EMU como pantalla de inicio", "Abre los ajustes de app de inicio de Android", Icons.Filled.Home) {
            open(Intent(Settings.ACTION_HOME_SETTINGS))
        },
        SettingItem.Action("Permiso de acceso a archivos", if (hasStorageAccess(context)) "Concedido" else "Pendiente", Icons.Filled.Folder) { requestStorageAccess(context) },
        SettingItem.Action("Ajustes de Android", icon = Icons.Filled.Android) { open(Intent(Settings.ACTION_SETTINGS)) },
        SettingItem.Action("Ajustes de Wi-Fi", icon = Icons.Filled.Tv) { open(Intent(Settings.ACTION_WIFI_SETTINGS)) },
        SettingItem.Action("Mandos Bluetooth", icon = Icons.Filled.Bluetooth) { nav.navigate(Routes.BLUETOOTH) },
        SettingItem.Action("Ajustes de Bluetooth de Android", icon = Icons.Filled.Gamepad) { open(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) },
        SettingItem.Action("Información de esta app") { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))) },
    )
}

private fun backupPage(c: PageCtx): List<SettingItem> = with(c) {
    val target = File(s.configDir, "settings-backup.json")
    listOf(
        SettingItem.Action("Exportar ajustes", target.path) {
            app.settings.exportTo(target).onSuccess { toast("Guardado en ${it.path}") }.onFailure { toast("Error: ${it.message}") }
        },
        SettingItem.Action("Importar ajustes", if (target.exists()) "Desde ${target.name}" else "No hay copia") {
            app.settings.importFrom(target).onSuccess { toast("Ajustes importados") }.onFailure { toast("Error: ${it.message}") }
        },
        SettingItem.Action("Restablecer todos los ajustes", "No borra juegos ni medios") { app.settings.reset(); toast("Ajustes restablecidos") },
    )
}

private fun aboutPage(c: PageCtx): List<SettingItem> = with(c) {
    listOf(
        SettingItem.Action("Manual de Andro-EMU", "Todas las opciones, paso a paso y preguntas frecuentes (sin internet)", Icons.Filled.Info) { nav.navigate(Routes.MANUAL) },
        SettingItem.Info("Versión", BuildConfigInfo.versionName(context)),
        SettingItem.Info("Sistemas definidos", "${lib.systems.size}"),
        SettingItem.Info("Juegos en la biblioteca", "${lib.allGames().size}"),
        SettingItem.Info("Juegos scrapeados", "${lib.allGames().count { it.scraped }}"),
        SettingItem.Info("Carpeta de configuración", s.configDir),
        SettingItem.Info("Medios", app.scraper.mediaRoot(s).path),
        SettingItem.Info("Licencia", "Código propio. Datos de scraping © de cada servicio."),
    )
}

@Composable
private fun PinOverlay(onResult: (String) -> Unit, onDismiss: () -> Unit) {
    val item = SettingItem.TextValue("Introduce el PIN", "", password = true, numeric = true) { onResult(it) }
    SettingsTextPrompt(item, onDismiss)
}


/**
 * Convierte la carpeta elegida en el navegador de Android (content://…/tree/<volumen>:<ruta>)
 * en una ruta normal (/storage/…), que Andro-EMU lee directamente con el permiso de archivos.
 */
internal fun treeUriToPath(context: Context, uri: Uri): String? = runCatching {
    val docId = android.provider.DocumentsContract.getTreeDocumentId(uri)
    val vol = docId.substringBefore(':')
    val rel = docId.substringAfter(':', "").trim('/')
    val root = if (vol.equals("primary", true)) android.os.Environment.getExternalStorageDirectory().absolutePath else {
        val sm = context.getSystemService(android.os.storage.StorageManager::class.java)
        val v = sm?.storageVolumes?.firstOrNull { it.uuid.equals(vol, true) }
        (if (android.os.Build.VERSION.SDK_INT >= 30) v?.directory?.absolutePath else null) ?: "/storage/$vol"
    }
    val f = if (rel.isEmpty()) File(root) else File(root, rel)
    f.absolutePath.takeIf { f.isDirectory }
}.getOrNull()
