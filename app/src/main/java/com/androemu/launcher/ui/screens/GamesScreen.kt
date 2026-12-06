package com.androemu.launcher.ui.screens

import com.androemu.launcher.data.retroarchAllowed
import android.content.Context
import com.androemu.launcher.ui.components.GameVideo
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import com.androemu.launcher.data.RaProfile
import com.androemu.launcher.data.BuiltInEmulators
import com.androemu.launcher.launch.Netplay as NetplayHost
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Wifi
import android.net.Uri
import android.os.VibrationEffect
import android.os.Vibrator
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.androemu.launcher.data.Collections
import com.androemu.launcher.data.CoverAspect
import com.androemu.launcher.data.GameFilter
import com.androemu.launcher.data.GameQuery
import com.androemu.launcher.data.GameViewStyle
import com.androemu.launcher.data.ListDensity
import com.androemu.launcher.data.SortOrder
import com.androemu.launcher.data.UiMode
import com.androemu.launcher.input.InputAction
import com.androemu.launcher.model.EmulatorDef
import com.androemu.launcher.model.Game
import com.androemu.launcher.model.GameSystem
import com.androemu.launcher.model.MediaType
import com.androemu.launcher.model.SystemKind
import com.androemu.launcher.ui.OnInputAction
import com.androemu.launcher.ui.Routes
import com.androemu.launcher.ui.components.FocusCard
import com.androemu.launcher.ui.components.GameArt
import com.androemu.launcher.ui.components.HelpBar
import com.androemu.launcher.ui.components.LocalApp
import com.androemu.launcher.ui.components.LocalSettings
import com.androemu.launcher.ui.components.MarqueeText
import com.androemu.launcher.ui.components.MenuEntry
import com.androemu.launcher.ui.components.OverlayMenu
import com.androemu.launcher.ui.components.RatingStars
import com.androemu.launcher.ui.components.ScreenBackground
import com.androemu.launcher.ui.components.StatusCluster
import com.androemu.launcher.ui.theme.LocalLook
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import com.androemu.launcher.ActivityEvents
import com.androemu.launcher.scrape.RomIdentifier
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState

private sealed interface Overlay {
    data object Options : Overlay
    data object Sort : Overlay
    data object Filter : Overlay
    data object Search : Overlay
    data object View : Overlay
    data class Emulator(val game: Game?, val forSystem: Boolean) : Overlay
    data class Collection(val game: Game) : Overlay
    data class Confirm(val game: Game) : Overlay
    data class Info(val game: Game) : Overlay
    data class Netplay(val game: Game) : Overlay
    data class GameMenu(val game: Game) : Overlay
    data class Identify(val game: Game) : Overlay
}

@Composable
fun GamesScreen(nav: NavHostController, systemId: String) {
    val app = LocalApp.current
    val s = LocalSettings.current
    val p = LocalLook.current.palette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lib by app.library.state.collectAsStateWithLifecycle()

    val system: GameSystem = lib.system(systemId) ?: GameQuery.collectionSystems(lib, s).firstOrNull { it.id == systemId }
        ?: GameSystem(systemId, systemId)
    val sort = s.perSystemSort[systemId] ?: s.defaultSort
    var filter by remember { mutableStateOf(GameFilter()) }
    val keepOrder = (systemId == Collections.RECENT || systemId == Collections.MOST_PLAYED) && sort == s.defaultSort
    val games = remember(lib, s, filter, sort, systemId) {
        GameQuery.apply(GameQuery.visibleGames(lib, s, systemId), sort, filter, s, keepOrder)
    }
    val view = s.perSystemGameView[systemId] ?: s.gameViewStyle

    var selected by rememberSaveable(systemId) { mutableIntStateOf(0) }
    if (selected >= games.size && games.isNotEmpty()) selected = games.size - 1
    val current = games.getOrNull(selected)
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    var launching by remember { mutableStateOf<Game?>(null) }
    val focusers = remember(games.size) { List(games.size) { FocusRequester() } }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = (selected - 3).coerceAtLeast(0))
    val gridState = rememberLazyGridState(initialFirstVisibleItemIndex = selected)

    fun focus(i: Int) {
        if (games.isEmpty()) return
        val idx = i.coerceIn(0, games.size - 1)
        selected = idx
        scope.launch {
            when (view) {
                GameViewStyle.GRID -> gridState.scrollToItem(idx)
                else -> listState.scrollToItem((idx - 3).coerceAtLeast(0))
            }
            delay(30)
            runCatching { focusers[idx].requestFocus() }
        }
    }

    fun doLaunch(g: Game, emu: EmulatorDef? = null) {
        scope.launch {
            if (s.launchAnimation && s.animations) { launching = g; delay(650) }
            if (s.vibrateOnLaunch) vibrate(context)
            val err = app.launcher.launch(g, lib, s, emu)
            launching = null
            if (err != null) Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            else if (s.trackPlayStats) app.library.markPlayed(g.id)
        }
    }

    fun requestLaunch(g: Game) {
        if (s.confirmLaunch) overlay = Overlay.Confirm(g) else doLaunch(g)
    }

    val pickCover = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        val g = current ?: return@rememberLauncherForActivityResult
        if (uri != null) scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val r = runCatching { app.scraper.importMedia(g, MediaType.BOX_FRONT, uri, s) }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                Toast.makeText(context, r.fold({ "Carátula guardada como ${it.name}" }, { "No se pudo copiar la imagen: ${it.message}" }), Toast.LENGTH_LONG).show()
            }
        }
    }

    // Mantener Aceptar (A / X de PlayStation) sobre un juego abre su submenú individual.
    val longAcceptOn = overlay == null && launching == null && games.isNotEmpty()
    DisposableEffect(longAcceptOn) {
        ActivityEvents.longAcceptEnabled = longAcceptOn
        onDispose { ActivityEvents.longAcceptEnabled = false }
    }
    val currentNow by rememberUpdatedState(current)
    LaunchedEffect(Unit) {
        ActivityEvents.longAccept.collect { if (overlay == null) currentNow?.let { overlay = Overlay.GameMenu(it) } }
    }
    fun openGameMenu() { games.getOrNull(selected)?.let { overlay = Overlay.GameMenu(it) } }

    OnInputAction(enabled = overlay == null && launching == null) { a ->
        when (a) {
            InputAction.MENU -> nav.navigate(Routes.settings("root"))
            InputAction.OPTIONS -> overlay = Overlay.Options
            InputAction.FAVORITE -> current?.let { app.library.toggleFavorite(it.id) }
            InputAction.SEARCH -> overlay = Overlay.Search
            InputAction.RANDOM -> if (games.isNotEmpty()) focus(games.indices.random())
            InputAction.PAGE_DOWN -> focus(selected + if (s.fastScrollOneByOne) 1 else s.fastScrollStep)
            InputAction.PAGE_UP -> focus(selected - if (s.fastScrollOneByOne) 1 else s.fastScrollStep)
            InputAction.LETTER_DOWN, InputAction.LETTER_UP -> if (s.l2r2SwitchSystem) {
                // Cambia a la consola anterior/siguiente del carrusel, sin apilar pantallas:
                // B sigue volviendo al carrusel de consolas.
                val ids = GameQuery.visibleSystems(lib, s).map { it.system.id }
                val i = ids.indexOf(systemId)
                if (ids.size > 1) {
                    val next = ids[((if (i < 0) 0 else i) + (if (a == InputAction.LETTER_DOWN) 1 else -1) + ids.size) % ids.size]
                    val here = nav.currentBackStackEntry?.destination?.id
                    nav.navigate(Routes.games(next)) {
                        if (here != null) popUpTo(here) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            } else {
                fun letterAt(i: Int) = GameQuery.sortKeyName(games[i], s).firstOrNull()
                if (games.isEmpty()) return@OnInputAction
                val letter = letterAt(selected)
                val idx = if (a == InputAction.LETTER_DOWN) {
                    (selected + 1 until games.size).firstOrNull { letterAt(it) != letter } ?: 0
                } else {
                    val prev = (selected - 1 downTo 0).firstOrNull { letterAt(it) != letter }
                    if (prev == null) games.size - 1 else {
                        val l2 = letterAt(prev)
                        var st = prev
                        while (st > 0 && letterAt(st - 1) == l2) st--
                        st
                    }
                }
                focus(idx)
            }
            else -> Unit
        }
    }
    BackHandler(enabled = filter.active && overlay == null) { filter = GameFilter() }

    val fanart = current?.media?.get(MediaType.FANART) ?: current?.media?.get(MediaType.SCREENSHOT)
    ScreenBackground(accent = systemColor(system), fanart = fanart) {
        Column(Modifier.fillMaxSize()) {
            Header(system, games.size, filter, sort, onMenu = { overlay = Overlay.Options }, onSearch = { overlay = Overlay.Search })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (games.isEmpty()) {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (filter.active) "Ningún juego coincide con el filtro" else "No hay juegos aquí", color = p.text, style = MaterialTheme.typography.titleLarge)
                        if (filter.active) Text("Pulsa Atrás para quitar el filtro", color = p.textDim)
                    }
                } else when (view) {
                    GameViewStyle.DETAILED -> DetailedView(games, selected, focusers, listState, { selected = it }, ::requestLaunch) { openGameMenu() }
                    GameViewStyle.COMPACT -> CompactView(games, focusers, listState, { selected = it }, ::requestLaunch) { openGameMenu() }
                    GameViewStyle.GRID -> GridView(games, focusers, gridState, { selected = it }, ::requestLaunch) { openGameMenu() }
                    GameViewStyle.BIG_COVER -> BigCoverView(games, selected, focusers, listState, { selected = it }, ::requestLaunch) { openGameMenu() }
                    GameViewStyle.CAROUSEL_V -> VerticalCarouselView(games, selected, focusers, listState, { selected = it }, ::requestLaunch) { openGameMenu() }
                }
                if (s.showScrollLetter && current != null && games.size > 30) {
                    Text(
                        GameQuery.sortKeyName(current, s).take(1).uppercase(),
                        color = p.text.copy(alpha = 0.18f), fontSize = 96.sp, fontWeight = FontWeight.Black,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp),
                    )
                }
            }
            HelpBar(listOf("A" to "Jugar", "Mantener A" to "Menú del juego", "B" to "Atrás", "Y" to "Favorito", "X" to "Buscar", "SELECT" to "Opciones", "L/R" to "Página", "L2/R2" to if (s.l2r2SwitchSystem) "Consola" else "Letra"))
        }
    }

    LaunchedEffect(games.size, view) { if (games.isNotEmpty()) { delay(60); runCatching { focusers[selected.coerceIn(0, games.size - 1)].requestFocus() } } }

    // ---------- Capas superpuestas ----------
    when (val o = overlay) {
        null -> Unit
        Overlay.Options -> {
            val g = current
            val inKid = s.uiMode != UiMode.FULL
            val entries = buildList {
                if (g != null) {
                    add(MenuEntry("Jugar", g.name, Icons.Filled.PlayArrow) { overlay = null; requestLaunch(g) })
                    add(MenuEntry(if (g.favorite) "Quitar de favoritos" else "Añadir a favoritos", icon = if (g.favorite) Icons.Filled.StarBorder else Icons.Filled.Star) {
                        app.library.toggleFavorite(g.id); overlay = null
                    })
                    add(MenuEntry("Información del juego", icon = Icons.Filled.Info) { overlay = Overlay.Info(g) })
                    if (!g.isAndroidApp && lib.system(g.systemId)?.retroarchCores?.isNotEmpty() == true) add(MenuEntry("Jugar en red (anfitrión)", "Netplay con laptops y celular", Icons.Filled.Wifi) { overlay = Overlay.Netplay(g) })
                    if (!g.isAndroidApp) add(MenuEntry("Emulador para este juego", g.emulatorOverride ?: "Por defecto", Icons.Filled.SportsEsports) { overlay = Overlay.Emulator(g, false) })
                    add(MenuEntry("Añadir a colección…", icon = Icons.Filled.PlaylistAdd) { overlay = Overlay.Collection(g) })
                    if (!inKid) {
                        add(MenuEntry("Editar metadatos", icon = Icons.Filled.Edit) { overlay = null; nav.navigate(Routes.edit(g.id)) })
                        add(MenuEntry("Elegir carátula desde archivo", icon = Icons.Filled.Image) { overlay = null; pickCover.launch("image/*") })
                        add(MenuEntry("Elegir otros medios desde archivo", "Vídeo, captura, logo, fondo…", Icons.Filled.Image) { overlay = null; nav.navigate(Routes.edit(g.id)) })
                        add(MenuEntry("Scrapear este juego", icon = Icons.Filled.CloudDownload) {
                            overlay = null; app.scraper.start(listOf(g)); Toast.makeText(context, "Buscando datos de ${g.name}…", Toast.LENGTH_SHORT).show()
                        })
                        add(MenuEntry(if (g.hidden) "Mostrar juego" else "Ocultar juego", icon = Icons.Filled.Block) {
                            app.library.updateGame(g.id) { it.copy(hidden = !it.hidden) }; overlay = null
                        })
                        add(MenuEntry(if (g.kidGame) "Quitar de modo infantil" else "Marcar apto para niños", icon = Icons.Filled.Star) {
                            app.library.updateGame(g.id) { it.copy(kidGame = !it.kidGame) }; overlay = null
                        })
                    }
                }
                add(MenuEntry("Buscar", filter.text.ifBlank { null }, Icons.Filled.Search) { overlay = Overlay.Search })
                add(MenuEntry("Ordenar por", sort.label, Icons.Filled.Sort) { overlay = Overlay.Sort })
                add(MenuEntry("Filtrar", if (filter.active) "Activo" else "Ninguno", Icons.Filled.FilterList) { overlay = Overlay.Filter })
                add(MenuEntry("Juego aleatorio", icon = Icons.Filled.Shuffle) { overlay = null; if (games.isNotEmpty()) focus(games.indices.random()) })
                add(MenuEntry("Vista de la lista", view.label, Icons.Filled.ViewModule) { overlay = Overlay.View })
                if (!inKid) {
                    if (system.kind == SystemKind.ROMS) add(MenuEntry("Emulador del sistema", s.systemEmulator[system.id] ?: "Automático", Icons.Filled.SportsEsports) { overlay = Overlay.Emulator(null, true) })
                    if (system.kind == SystemKind.ROMS) add(MenuEntry("Ajustes de ${system.shortName}", "Mando, pantalla, resolución…", Icons.Filled.Tune) { overlay = null; nav.navigate(Routes.settings("system:${system.id}")) })
                    add(MenuEntry("Scrapear este sistema", "${games.size} juegos", Icons.Filled.CloudDownload) { overlay = null; nav.navigate(Routes.scraper(systemId)) })
                    if (system.kind == SystemKind.ANDROID_APPS) add(MenuEntry("Elegir qué apps mostrar", icon = Icons.Filled.Add) { overlay = null; nav.navigate(Routes.settings("apps")) })
                    add(MenuEntry("Ajustes", icon = Icons.Filled.Settings) { overlay = null; nav.navigate(Routes.settings("root")) })
                }
            }
            OverlayMenu("Opciones", entries, onDismiss = { overlay = null }, subtitle = system.name)
        }
        Overlay.Sort -> OverlayMenu("Ordenar por", SortOrder.entries.map { o2 ->
            MenuEntry(o2.label, if (o2 == sort) "●" else null) {
                app.settings.update { it.copy(perSystemSort = it.perSystemSort + (systemId to o2)) }; overlay = null
            }
        } + MenuEntry("Usar este orden en todos los sistemas", icon = Icons.Filled.Sort) {
            app.settings.update { it.copy(defaultSort = sort, perSystemSort = emptyMap()) }; overlay = null
        }, onDismiss = { overlay = null })
        Overlay.View -> OverlayMenu("Vista de ${system.shortName}", listOf(
            MenuEntry("Por defecto (${s.gameViewStyle.label})", if (systemId !in s.perSystemGameView) "●" else null) {
                app.settings.update { it.copy(perSystemGameView = it.perSystemGameView - systemId) }; overlay = null
            },
        ) + GameViewStyle.entries.map { v ->
            MenuEntry(v.label, if (systemId in s.perSystemGameView && v == view) "●" else null) {
                app.settings.update { it.copy(perSystemGameView = it.perSystemGameView + (systemId to v)) }; overlay = null
            }
        } + MenuEntry("Usar esta vista en todos los sistemas", icon = Icons.Filled.Brush) {
            app.settings.update { it.copy(gameViewStyle = view, perSystemGameView = emptyMap()) }; overlay = null
        }, onDismiss = { overlay = null })
        Overlay.Filter -> {
            val all = GameQuery.visibleGames(lib, s, systemId)
            val entries = buildList {
                add(MenuEntry("Solo favoritos", if (filter.onlyFavorites) "Sí" else "No") { filter = filter.copy(onlyFavorites = !filter.onlyFavorites) })
                add(MenuEntry("Solo sin jugar", if (filter.onlyUnplayed) "Sí" else "No") { filter = filter.copy(onlyUnplayed = !filter.onlyUnplayed) })
                add(MenuEntry("Valoración mínima", if (filter.minRating > 0) "${(filter.minRating * 5).toInt()}★" else "Cualquiera") {
                    filter = filter.copy(minRating = if (filter.minRating >= 0.8f) 0f else filter.minRating + 0.2f)
                })
                val players = GameQuery.playersOptions(all)
                if (players.isNotEmpty()) add(MenuEntry("Jugadores", filter.players ?: "Todos") {
                    val idx = players.indexOf(filter.players)
                    filter = filter.copy(players = players.getOrNull(idx + 1))
                })
                GameQuery.genres(all).forEach { g -> add(MenuEntry("Género: $g", if (filter.genre == g) "●" else null) { filter = filter.copy(genre = if (filter.genre == g) null else g) }) }
                add(MenuEntry("Quitar todos los filtros", icon = Icons.Filled.FilterList) { filter = GameFilter(); overlay = null })
            }
            OverlayMenu("Filtrar", entries, onDismiss = { overlay = null })
        }
        Overlay.Search -> SearchOverlay(filter.text, onDone = { t -> filter = filter.copy(text = t); overlay = null; selected = 0 }, onDismiss = { overlay = null })
        is Overlay.Emulator -> {
            val sample = o.game ?: games.firstOrNull { !it.isAndroidApp } ?: lib.games[systemId]?.firstOrNull()
            val options = if (sample != null) app.launcher.emulatorsFor(sample, lib, s.retroarchAllowed(sample.systemId)) else emptyList()
            val currentId = if (o.forSystem) s.systemEmulator[systemId] else o.game?.emulatorOverride
            val entries = buildList {
                add(MenuEntry(if (o.forSystem) "Automático (primero instalado)" else "Usar el del sistema", if (currentId == null) "●" else null) {
                    if (o.forSystem) app.settings.update { it.copy(systemEmulator = it.systemEmulator - systemId) }
                    else app.library.updateGame(o.game!!.id) { it.copy(emulatorOverride = null) }
                    overlay = null
                })
                options.forEach { e ->
                    val installed = app.launcher.isInstalled(e, s)
                    add(MenuEntry(e.name, if (e.id == currentId) "●" else if (installed) "Instalado" else "No instalado", enabled = true) {
                        if (o.forSystem) app.settings.update { it.copy(systemEmulator = it.systemEmulator + (systemId to e.id)) }
                        else app.library.updateGame(o.game!!.id) { it.copy(emulatorOverride = e.id) }
                        overlay = null
                    })
                }
            }
            OverlayMenu(if (o.forSystem) "Emulador para ${system.name}" else "Emulador para ${o.game?.name}", entries, onDismiss = { overlay = null })
        }
        is Overlay.Collection -> {
            val entries = lib.collections.map { c ->
                MenuEntry(c.name, if (o.game.id in c.gameIds) "✓" else null) { app.library.toggleInCollection(c.id, o.game.id); overlay = null }
            } + MenuEntry("Nueva colección…", icon = Icons.Filled.Add) {
                val c = app.library.createCollection("Colección ${lib.collections.size + 1}")
                app.library.toggleInCollection(c.id, o.game.id); overlay = null
                Toast.makeText(context, "Creada \"${c.name}\". Puedes renombrarla en Ajustes › Colecciones.", Toast.LENGTH_LONG).show()
            }
            OverlayMenu("Colecciones", entries, onDismiss = { overlay = null }, subtitle = o.game.name)
        }
        is Overlay.Confirm -> OverlayMenu("¿Jugar a ${o.game.name}?", listOf(
            MenuEntry("Jugar", icon = Icons.Filled.PlayArrow) { overlay = null; doLaunch(o.game) },
            MenuEntry("Cancelar") { overlay = null },
        ), onDismiss = { overlay = null })
        is Overlay.Info -> InfoOverlay(o.game, system, onDismiss = { overlay = null })
        is Overlay.GameMenu -> {
            val g = o.game
            val inKid = s.uiMode != UiMode.FULL
            val entries = buildList {
                add(MenuEntry("Jugar", icon = Icons.Filled.PlayArrow) { overlay = null; requestLaunch(g) })
                if (!inKid) {
                    add(MenuEntry("Scrapear este juego", "Busca carátula, vídeo y datos", Icons.Filled.CloudDownload) {
                        overlay = null; app.scraper.start(listOf(g)); Toast.makeText(context, "Buscando datos de ${g.name}…", Toast.LENGTH_SHORT).show()
                    })
                    if (!g.isAndroidApp) add(MenuEntry("Identificar y renombrar", "Solo este juego, por su huella", Icons.Filled.Search) { overlay = Overlay.Identify(g) })
                    add(MenuEntry("Elegir carátula desde archivo", icon = Icons.Filled.Image) { overlay = null; pickCover.launch("image/*") })
                    add(MenuEntry("Elegir otros medios desde archivo", "Vídeo, captura, logo, fondo…", Icons.Filled.Image) { overlay = null; nav.navigate(Routes.edit(g.id)) })
                    add(MenuEntry("Editar metadatos", icon = Icons.Filled.Edit) { overlay = null; nav.navigate(Routes.edit(g.id)) })
                }
                add(MenuEntry(if (g.favorite) "Quitar de favoritos" else "Añadir a favoritos", icon = if (g.favorite) Icons.Filled.StarBorder else Icons.Filled.Star) {
                    app.library.toggleFavorite(g.id); overlay = null
                })
                add(MenuEntry("Información del juego", icon = Icons.Filled.Info) { overlay = Overlay.Info(g) })
                add(MenuEntry("Más opciones…", icon = Icons.Filled.Tune) { overlay = Overlay.Options })
            }
            OverlayMenu(g.name, entries, onDismiss = { overlay = null }, subtitle = g.fileName)
        }
        is Overlay.Identify -> {
            val g = o.game
            var status by remember(o) { mutableStateOf("Preparando…") }
            var result by remember(o) { mutableStateOf<RomIdentifier.Result?>(null) }
            var renaming by remember(o) { mutableStateOf(false) }
            LaunchedEffect(o) {
                result = withContext(Dispatchers.IO) {
                    runCatching { RomIdentifier.identify(g, lib.system(g.systemId), s) { msg -> status = msg } }
                        .getOrElse { e -> if (e is kotlinx.coroutines.CancellationException) throw e else RomIdentifier.Result.NotFound("Error al leer el archivo: ${e.message}") }
                }
            }
            when (val r = result) {
                null -> OverlayMenu("Identificando…", listOf(
                    MenuEntry(status, enabled = false) {},
                    MenuEntry("Cancelar") { overlay = null },
                ), onDismiss = { overlay = null }, subtitle = g.fileName)
                is RomIdentifier.Result.AlreadyOk -> OverlayMenu("El nombre ya es el oficial", listOf(
                    MenuEntry("Nombre", g.fileName, enabled = false) {},
                    MenuEntry("Encontrado en", r.match.source, enabled = false) {},
                    MenuEntry("Aceptar") { overlay = null },
                ), onDismiss = { overlay = null })
                is RomIdentifier.Result.NotFound -> OverlayMenu("No se pudo identificar", listOf(
                    MenuEntry("Aceptar") { overlay = null },
                    MenuEntry("Abrir la carpeta de DATs", RomIdentifier.datDir(s).absolutePath, Icons.Filled.Folder) {
                        com.androemu.launcher.ui.components.FolderOpener.open(context, RomIdentifier.datDir(s))
                    },
                ), onDismiss = { overlay = null }, subtitle = r.message)
                is RomIdentifier.Result.Found -> OverlayMenu("¿Renombrar con el nombre oficial?", listOf(
                    MenuEntry("Ahora", g.fileName, enabled = false) {},
                    MenuEntry("Nuevo", r.newFile.name, enabled = false) {},
                    MenuEntry("Encontrado en", r.match.source, enabled = false) {},
                    MenuEntry(if (renaming) "Renombrando…" else "Renombrar ahora", icon = Icons.Filled.Edit, enabled = !renaming) {
                        renaming = true
                        scope.launch {
                            val err = withContext(Dispatchers.IO) { app.library.renameRomFile(g.id, r.newFile, r.match.officialName) }
                            overlay = null
                            Toast.makeText(context, err ?: "Renombrado: ${r.newFile.name}", Toast.LENGTH_LONG).show()
                        }
                    },
                    MenuEntry("Cancelar") { overlay = null },
                ), onDismiss = { overlay = null }, subtitle = "Se conservan favoritos, partidas, colecciones y medios.")
            }
        }
        is Overlay.Netplay -> {
            val ips = remember { NetplayHost.localIps() }
            val system = lib.system(o.game.systemId) ?: system
            val core = NetplayHost.coreFor(s, system)
            val entries = listOf(
                MenuEntry("IP de la BOX", ips.firstOrNull() ?: "Sin red", enabled = false) {},
                MenuEntry("Puerto", "${s.netplayPort}", enabled = false) {},
                MenuEntry("Core", core ?: "-", enabled = false) {},
                MenuEntry("Empezar como anfitrión", "${s.netplayPlayers} jugadores", Icons.Filled.PlayArrow) {
                    overlay = null
                    if (core == null) { Toast.makeText(context, "Este sistema no tiene core de RetroArch", Toast.LENGTH_LONG).show(); return@MenuEntry }
                    scope.launch {
                        val emu = BuiltInEmulators.retroarch(core, listOf(system.id))
                        val extra = NetplayHost.hostCfg(s)
                        val tap = NetplayHost.multitapFor(system.id, s.netplayPlayers)
                        val s2 = if (tap == null) s else s.copy(raSystems = s.raSystems + (system.id to (s.raSystems[system.id] ?: RaProfile()).copy(multitap = tap)))
                        val err = app.launcher.launch(o.game, lib, s2.copy(raGenerateConfig = true), emu, extra)
                        if (err != null) Toast.makeText(context, err, Toast.LENGTH_LONG).show()
                        else {
                            NetplayHost.scheduleAutoHost(s)
                            Toast.makeText(context, "Anfitrión en ${ips.firstOrNull() ?: "?"}:${s.netplayPort}. Si no se activa solo: menú de RetroArch › Netplay › Hospedar.", Toast.LENGTH_LONG).show()
                            if (s.trackPlayStats) app.library.markPlayed(o.game.id)
                        }
                    }
                },
                MenuEntry("Crear kit para laptops y celular", "Se guarda en netplay-kit.zip", Icons.Filled.Folder) {
                    overlay = null
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { runCatching { NetplayHost.writeKit(context, s, system, o.game) } }
                        Toast.makeText(context, r.fold({ "Kit creado: ${it.absolutePath}" }, { "No se pudo crear el kit: ${it.message}" }), Toast.LENGTH_LONG).show()
                    }
                },
                MenuEntry("Ajustes de Netplay", icon = Icons.Filled.Settings) { overlay = null; nav.navigate(Routes.settings("netplay")) },
                MenuEntry("Cancelar") { overlay = null },
            )
            OverlayMenu("Jugar en red", entries, onDismiss = { overlay = null }, subtitle = o.game.name)
        }
    }

    AnimatedVisibility(launching != null, enter = fadeIn(), exit = fadeOut()) {
        launching?.let { g ->
            Box(Modifier.fillMaxSize().background(p.background.copy(alpha = 0.92f)), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    GameArt(g, MediaType.BOX_FRONT, Modifier.height(260.dp).aspectRatio(s.coverAspect.ratio).clip(RoundedCornerShape(LocalLook.current.corner.dp)), fallbackColor = systemColor(system))
                    Spacer(Modifier.height(16.dp))
                    Text("Iniciando ${g.name}…", color = p.text, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
    }
}

private fun vibrate(context: Context) {
    runCatching {
        val v = context.getSystemService(Vibrator::class.java)
        v?.vibrate(VibrationEffect.createOneShot(40, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}

@Composable
private fun Header(system: GameSystem, count: Int, filter: GameFilter, sort: SortOrder, onMenu: () -> Unit, onSearch: () -> Unit) {
    val p = LocalLook.current.palette
    val s = LocalSettings.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(system.name, style = MaterialTheme.typography.headlineSmall, color = p.text, fontWeight = FontWeight.Bold, maxLines = 1)
            val extra = buildList {
                if (s.showGameCount) add("$count ${if (system.kind == SystemKind.ANDROID_APPS) "apps" else "juegos"}")
                add(sort.label)
                if (filter.text.isNotBlank()) add("Búsqueda: \"${filter.text}\"")
                else if (filter.active) add("Filtro activo")
            }
            Text(extra.joinToString(" · "), style = MaterialTheme.typography.labelLarge, color = p.textDim)
        }
        StatusCluster()
        if (s.enableTouchButtons) {
            IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, "Buscar", tint = p.text) }
            IconButton(onClick = onMenu) { Icon(Icons.Filled.Settings, "Opciones", tint = p.text) }
        }
    }
}

@Composable
private fun rowHeight(): androidx.compose.ui.unit.Dp = when (LocalSettings.current.listDensity) {
    ListDensity.COMPACT -> 40.dp
    ListDensity.NORMAL -> 52.dp
    ListDensity.LARGE -> 68.dp
}

@Composable
private fun GameRow(g: Game, i: Int, focusers: List<FocusRequester>, onFocus: (Int) -> Unit, onLaunch: (Game) -> Unit, onOptions: () -> Unit, showThumb: Boolean) {
    val p = LocalLook.current.palette
    val s = LocalSettings.current
    FocusCard(
        Modifier.fillMaxWidth().height(rowHeight()),
        onClick = { onLaunch(g) }, onLongClick = { onFocus(i); onOptions() }, onFocus = { onFocus(i) },
        focusRequester = focusers[i], background = Color.Transparent, shapeRadius = (LocalLook.current.corner * 0.6f).toInt(),
    ) { focused ->
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (showThumb) {
                GameArt(g, MediaType.BOX_FRONT, Modifier.fillMaxHeight(0.8f).aspectRatio(0.75f).clip(RoundedCornerShape(4.dp)))
                Spacer(Modifier.width(10.dp))
            }
            if (g.favorite && s.showFavoriteBadge) {
                Icon(Icons.Filled.Star, null, tint = Color(0xFFFFC107), modifier = Modifier.size(16.dp)); Spacer(Modifier.width(6.dp))
            }
            MarqueeText(g.name, MaterialTheme.typography.titleMedium, if (focused) p.text else p.text.copy(alpha = 0.85f), focused, Modifier.weight(1f), if (focused) FontWeight.Bold else null)
            if (g.hidden) Text("oculto", color = p.textDim, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun DetailedView(
    games: List<Game>, selected: Int, focusers: List<FocusRequester>, state: androidx.compose.foundation.lazy.LazyListState,
    onFocus: (Int) -> Unit, onLaunch: (Game) -> Unit, onOptions: () -> Unit,
) {
    Row(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        val lw = LocalLook.current.listWidth
        LazyColumn(state = state, modifier = Modifier.weight(lw).fillMaxHeight(), contentPadding = PaddingValues(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            itemsIndexed(games, key = { _, g -> g.id }) { i, g -> GameRow(g, i, focusers, onFocus, onLaunch, onOptions, showThumb = false) }
        }
        Spacer(Modifier.width(20.dp))
        games.getOrNull(selected)?.let { DetailPane(it, Modifier.weight(1f - lw).fillMaxHeight()) }
    }
}

@Composable
private fun CompactView(games: List<Game>, focusers: List<FocusRequester>, state: androidx.compose.foundation.lazy.LazyListState, onFocus: (Int) -> Unit, onLaunch: (Game) -> Unit, onOptions: () -> Unit) {
    LazyColumn(state = state, modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        itemsIndexed(games, key = { _, g -> g.id }) { i, g -> GameRow(g, i, focusers, onFocus, onLaunch, onOptions, showThumb = true) }
    }
}

@Composable
private fun GridView(games: List<Game>, focusers: List<FocusRequester>, state: androidx.compose.foundation.lazy.grid.LazyGridState, onFocus: (Int) -> Unit, onLaunch: (Game) -> Unit, onOptions: () -> Unit) {
    val s = LocalSettings.current
    val p = LocalLook.current.palette
    LazyVerticalGrid(
        columns = GridCells.Fixed(s.gridColumns.coerceIn(2, 10)), state = state,
        contentPadding = PaddingValues(20.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(games.size, key = { games[it].id }) { i ->
            val g = games[i]
            Column {
                FocusCard(
                    Modifier.fillMaxWidth().aspectRatio(s.coverAspect.ratio),
                    onClick = { onLaunch(g) }, onLongClick = { onFocus(i); onOptions() }, onFocus = { onFocus(i) }, focusRequester = focusers[i],
                ) { GameArt(g, MediaType.BOX_FRONT, Modifier.fillMaxSize(), contentScale = if (s.coverAspect == CoverAspect.CD) ContentScale.Fit else ContentScale.Crop) }
                Spacer(Modifier.height(4.dp))
                Text(g.name, color = p.textDim, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun BigCoverView(games: List<Game>, selected: Int, focusers: List<FocusRequester>, state: androidx.compose.foundation.lazy.LazyListState, onFocus: (Int) -> Unit, onLaunch: (Game) -> Unit, onOptions: () -> Unit) {
    val s = LocalSettings.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        LazyRow(
            state = state, modifier = Modifier.fillMaxWidth().height(LocalLook.current.carouselSize.dp),
            contentPadding = PaddingValues(horizontal = 60.dp, vertical = 20.dp), horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            itemsIndexed(games, key = { _, g -> g.id }) { i, g ->
                FocusCard(
                    Modifier.fillMaxHeight().aspectRatio(s.coverAspect.ratio),
                    onClick = { onLaunch(g) }, onLongClick = { onFocus(i); onOptions() },
                    onFocus = { onFocus(i); scope.launch { state.animateScrollToItem((i - 1).coerceAtLeast(0)) } }, focusRequester = focusers[i],
                ) { GameArt(g, MediaType.BOX_FRONT, Modifier.fillMaxSize()) }
            }
        }
        games.getOrNull(selected)?.let { DetailPane(it, Modifier.fillMaxWidth().weight(1f).padding(horizontal = 40.dp), showCover = false) }
    }
}

@Composable
private fun VerticalCarouselView(games: List<Game>, selected: Int, focusers: List<FocusRequester>, state: androidx.compose.foundation.lazy.LazyListState, onFocus: (Int) -> Unit, onLaunch: (Game) -> Unit, onOptions: () -> Unit) {
    val s = LocalSettings.current
    val look = LocalLook.current
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        LazyColumn(
            state = state, modifier = Modifier.width((look.carouselSize * 0.9f).dp).fillMaxHeight(),
            contentPadding = PaddingValues(vertical = 120.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            itemsIndexed(games, key = { _, g -> g.id }) { i, g ->
                val sel = i == selected
                FocusCard(
                    Modifier.width(((if (sel) 1f else 0.72f) * look.carouselSize * 0.8f).dp).aspectRatio(s.coverAspect.ratio),
                    onClick = { onLaunch(g) }, onLongClick = { onFocus(i); onOptions() },
                    onFocus = { onFocus(i); scope.launch { state.animateScrollToItem((i - 1).coerceAtLeast(0)) } }, focusRequester = focusers[i],
                ) { GameArt(g, MediaType.BOX_FRONT, Modifier.fillMaxSize()) }
            }
        }
        Spacer(Modifier.width(28.dp))
        games.getOrNull(selected)?.let { DetailPane(it, Modifier.weight(1f).fillMaxHeight(), showCover = false) }
    }
}

@Composable
private fun DetailPane(g: Game, modifier: Modifier, showCover: Boolean = true) {
    val p = LocalLook.current.palette
    val s = LocalSettings.current
    val corner = LocalLook.current.corner
    Column(modifier.padding(vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().fillMaxHeight(LocalLook.current.mediaSize)) {
            if (showCover) {
                GameArt(g, MediaType.BOX_FRONT, Modifier.fillMaxHeight().aspectRatio(s.coverAspect.ratio).clip(RoundedCornerShape(corner.dp)), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(14.dp))
            }
            val video = g.media[MediaType.VIDEO]?.takeIf { s.showVideoInDetail && File(it).exists() }
            val shot = g.media[MediaType.SCREENSHOT]?.takeIf { File(it).exists() } ?: g.media[MediaType.TITLE_SCREEN]?.takeIf { File(it).exists() }
            if (video != null || shot != null) {
                Box(Modifier.fillMaxHeight().weight(1f).clip(RoundedCornerShape(corner.dp))) {
                    var playing by remember(g.id) { mutableStateOf(false) }
                    if (shot != null && !playing) GameArt(g, if (g.media[MediaType.SCREENSHOT] != null) MediaType.SCREENSHOT else MediaType.TITLE_SCREEN, Modifier.fillMaxSize())
                    if (video != null) GameVideo(video, Modifier.fillMaxSize(), s.videoMuted, s.videoDelayMs) { playing = it }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (g.media[MediaType.LOGO]?.let { File(it).exists() } == true) {
            GameArt(g, MediaType.LOGO, Modifier.height(64.dp).widthIn(max = 260.dp), contentScale = ContentScale.Fit, fallbackColor = Color.Transparent)
        } else {
            Text(g.name, style = MaterialTheme.typography.headlineSmall, color = p.text, fontWeight = FontWeight.Bold, maxLines = 2)
        }
        if (s.showRatingStars) RatingStars(g.rating)
        val facts = listOfNotNull(
            g.releaseYear.takeIf { it > 0 }?.toString(), g.developer.ifBlank { null }, g.publisher.ifBlank { null }.takeIf { it != g.developer },
            g.genre.ifBlank { null }, g.players.ifBlank { null }?.let { "$it jug." },
        )
        if (facts.isNotEmpty()) Text(facts.joinToString(" · "), color = p.secondary, style = MaterialTheme.typography.bodyMedium)
        val stats = buildList {
            if (g.playCount > 0) add("Partidas: ${g.playCount}")
            if (g.lastPlayed > 0) add("Última: " + android.text.format.DateFormat.format("dd/MM/yyyy", g.lastPlayed))
        }
        if (stats.isNotEmpty()) Text(stats.joinToString(" · "), color = p.textDim, style = MaterialTheme.typography.labelMedium)
        if (s.showDescriptions && g.description.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(g.description, color = p.textDim, style = MaterialTheme.typography.bodyMedium, maxLines = 6, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun SearchOverlay(initial: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    val p = LocalLook.current.palette
    var text by remember { mutableStateOf(initial) }
    val fr = remember { FocusRequester() }
    BackHandler(onBack = onDismiss)
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.padding(top = 60.dp).widthIn(max = 600.dp).fillMaxWidth(0.9f).clip(RoundedCornerShape(16.dp)).background(p.surface).padding(16.dp)) {
            Text("Buscar", color = p.text, style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                modifier = Modifier.fillMaxWidth().focusRequester(fr),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onDone(text) }),
                placeholder = { Text("Nombre, archivo o desarrollador") },
            )
        }
    }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
}

@Composable
private fun InfoOverlay(g: Game, system: GameSystem, onDismiss: () -> Unit) {
    val p = LocalLook.current.palette
    BackHandler(onBack = onDismiss)
    val fr = remember { FocusRequester() }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.75f)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 760.dp).fillMaxWidth(0.92f).heightIn(max = 620.dp).clip(RoundedCornerShape(16.dp)).background(p.surface).padding(20.dp)
        ) {
            Row {
                GameArt(g, MediaType.BOX_FRONT, Modifier.height(220.dp).aspectRatio(0.75f).clip(RoundedCornerShape(10.dp)))
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(g.name, color = p.text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    RatingStars(g.rating)
                    val rows = listOf(
                        "Sistema" to system.name, "Año" to g.releaseYear.takeIf { it > 0 }?.toString(), "Desarrollador" to g.developer,
                        "Editor" to g.publisher, "Género" to g.genre, "Jugadores" to g.players, "Partidas" to g.playCount.toString(),
                        "Archivo" to g.fileName, "Tamaño" to if (g.fileSize > 0) "%.1f MB".format(g.fileSize / 1048576f) else null,
                        "Emulador" to g.emulatorOverride,
                    )
                    rows.forEach { (k, v) -> if (!v.isNullOrBlank()) Text("$k: $v", color = p.textDim, style = MaterialTheme.typography.bodyMedium) }
                }
            }
            Spacer(Modifier.height(12.dp))
            FocusCard(Modifier.fillMaxWidth().weight(1f, fill = false), onClick = onDismiss, focusRequester = fr, background = Color.Transparent) {
                Text(
                    g.description.ifBlank { "Sin descripción. Usa el scraper para descargarla o edítala a mano." },
                    color = p.text, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.verticalScroll(rememberScrollState()).padding(8.dp),
                )
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
}
