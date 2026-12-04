package com.androemu.launcher.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.androemu.launcher.data.GameQuery
import com.androemu.launcher.data.SystemEntry
import com.androemu.launcher.data.SystemViewStyle
import com.androemu.launcher.data.UiMode
import com.androemu.launcher.input.InputAction
import com.androemu.launcher.model.GameSystem
import com.androemu.launcher.model.SystemKind
import com.androemu.launcher.ui.OnInputAction
import com.androemu.launcher.ui.components.MenuEntry
import com.androemu.launcher.ui.components.OverlayMenu
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.Visibility
import com.androemu.launcher.ui.Routes
import com.androemu.launcher.ui.components.FocusCard
import com.androemu.launcher.ui.components.HelpBar
import com.androemu.launcher.ui.components.LocalApp
import com.androemu.launcher.ui.components.LocalSettings
import com.androemu.launcher.ui.components.ScreenBackground
import com.androemu.launcher.ui.components.StatusCluster
import com.androemu.launcher.ui.theme.LocalLook
import com.androemu.launcher.ui.theme.parseColor
import kotlinx.coroutines.launch

fun hasStorageAccess(context: android.content.Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
    else androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.READ_EXTERNAL_STORAGE) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED

fun requestStorageAccess(context: android.content.Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val i = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(i) }.onFailure {
            context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    } else {
        (context as? android.app.Activity)?.requestPermissions(arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE), 1)
    }
}

@Composable
fun systemColor(system: GameSystem): Color {
    val pack = LocalLook.current.pack
    return parseColor(pack?.pack?.systems?.get(system.id)?.color) ?: parseColor(system.color) ?: LocalLook.current.palette.primary
}

private val carouselStyles = setOf(SystemViewStyle.CONTROLLERS, SystemViewStyle.CONSOLES)

@Composable
fun SystemsScreen(nav: NavHostController) {
    val app = LocalApp.current
    val s = LocalSettings.current
    val p = LocalLook.current.palette
    val context = LocalContext.current
    val lib by app.library.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val entries = remember(lib, s) { GameQuery.visibleSystems(lib, s) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var hasAccess by remember { mutableStateOf(hasStorageAccess(context)) }
    LaunchedEffect(Unit) { hasAccess = hasStorageAccess(context) }

    val focusers = remember(entries.size) { List(entries.size) { FocusRequester() } }
    fun open(e: SystemEntry) {
        app.settings.update { it.copy(lastSystem = e.system.id) }
        nav.navigate(Routes.games(e.system.id))
    }

    var menu by remember { mutableIntStateOf(0) } // 0 nada, 1 opciones, 2 sistemas visibles
    OnInputAction(enabled = menu == 0) { a ->
        when (a) {
            InputAction.MENU -> nav.navigate(Routes.settings("root"))
            InputAction.OPTIONS -> menu = 1
            InputAction.RANDOM -> if (entries.isNotEmpty()) open(entries.random())
            InputAction.PAGE_DOWN -> if (entries.isNotEmpty()) { selected = (selected + 1) % entries.size; if (s.systemViewStyle !in carouselStyles) runCatching { focusers[selected].requestFocus() } }
            InputAction.PAGE_UP -> if (entries.isNotEmpty()) { selected = (selected - 1 + entries.size) % entries.size; if (s.systemViewStyle !in carouselStyles) runCatching { focusers[selected].requestFocus() } }
            else -> Unit
        }
    }

    val current = entries.getOrNull(selected.coerceIn(0, (entries.size - 1).coerceAtLeast(0)))
    val accent = current?.let { systemColor(it.system) }
    val sysBg = current?.let { LocalLook.current.pack?.file(LocalLook.current.pack?.pack?.systems?.get(it.system.id)?.background) }

    ScreenBackground(accent = accent, systemBackground = sysBg) {
        Column(Modifier.fillMaxSize()) {
            // Cabecera
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Andro-EMU", style = MaterialTheme.typography.headlineSmall, color = p.text, fontWeight = FontWeight.Black)
                Spacer(Modifier.width(12.dp))
                if (lib.scanning) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = p.secondary)
                else if (lib.lastScanMessage.isNotBlank()) Text(lib.lastScanMessage, style = MaterialTheme.typography.labelMedium, color = p.textDim)
                Spacer(Modifier.weight(1f))
                StatusCluster()
                if (s.enableTouchButtons) {
                    IconButton(onClick = { scope.launch { app.library.rescan() } }) { Icon(Icons.Filled.Refresh, "Reescanear", tint = p.text) }
                    IconButton(onClick = { nav.navigate(Routes.settings("root")) }) { Icon(Icons.Filled.Menu, "Menú", tint = p.text) }
                }
            }
            if (!hasAccess) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp).clip(RoundedCornerShape(12.dp)).background(p.surfaceHigh).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.FolderOpen, null, tint = p.secondary)
                    Spacer(Modifier.width(10.dp))
                    Text("Andro-EMU necesita acceso a los archivos para encontrar tus ROMs.", color = p.text, modifier = Modifier.weight(1f))
                    Button(onClick = { requestStorageAccess(context) }) { Text("Dar acceso") }
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (entries.isEmpty()) EmptyLibrary(nav, lib.allGames().count { !it.offline }) { scope.launch { hasAccess = hasStorageAccess(context); app.library.rescan() } }
                else when (s.systemViewStyle) {
                    SystemViewStyle.CONTROLLERS, SystemViewStyle.CONSOLES -> ControllerCarousel(
                        entries, selected, focusers.getOrNull(0), consoles = s.systemViewStyle == SystemViewStyle.CONSOLES,
                        onFocus = { selected = it }, onOpen = ::open,
                    )
                    SystemViewStyle.CAROUSEL -> Carousel(entries, selected, focusers, onFocus = { selected = it }, onOpen = ::open)
                    SystemViewStyle.VERTICAL -> VerticalSystems(entries, selected, focusers, onFocus = { selected = it }, onOpen = ::open)
                    SystemViewStyle.GRID -> GridSystems(entries, selected, focusers, onFocus = { selected = it }, onOpen = ::open)
                    SystemViewStyle.LIST -> VerticalSystems(entries, selected, focusers, compact = true, onFocus = { selected = it }, onOpen = ::open)
                }
            }
            HelpBar(listOf("A" to "Abrir", "START" to "Menú", "SELECT" to "Opciones", "L/R" to "Sistema", "L3" to "Aleatorio"))
        }
    }
    when (menu) {
        1 -> OverlayMenu("Opciones", buildList {
            add(MenuEntry("Sistemas visibles", "Elegir qué consolas salen en el carrusel", Icons.Filled.Visibility) { menu = 2 })
            add(MenuEntry("Vista de sistemas", s.systemViewStyle.label, Icons.Filled.ViewCarousel) {
                val all = SystemViewStyle.entries
                app.settings.update { it.copy(systemViewStyle = all[(all.indexOf(it.systemViewStyle) + 1) % all.size]) }
            })
            current?.let { e ->
                if (e.system.kind == com.androemu.launcher.model.SystemKind.ROMS) add(MenuEntry("Ajustes de ${e.system.shortName}", "Mando, pantalla, resolución, emulador", Icons.Filled.Tune) {
                    menu = 0; nav.navigate(Routes.settings("system:${e.system.id}"))
                })
            }
            add(MenuEntry("Reescanear juegos", icon = Icons.Filled.Refresh) { menu = 0; scope.launch { app.library.rescan() } })
            add(MenuEntry("Ajustes", icon = Icons.Filled.Menu) { menu = 0; nav.navigate(Routes.settings("root")) })
        }, onDismiss = { menu = 0 })
        2 -> {
            val all = lib.systems
            OverlayMenu("Sistemas visibles", all.map { sys ->
                val n = lib.games[sys.id]?.size ?: 0
                val visible = sys.id !in s.hiddenSystems
                MenuEntry(sys.name, (if (visible) "✓ visible" else "oculto") + if (n == 0 && sys.kind != com.androemu.launcher.model.SystemKind.ANDROID_APPS) " · sin juegos" else " · $n") {
                    app.settings.update { it.copy(hiddenSystems = if (visible) it.hiddenSystems + sys.id else it.hiddenSystems - sys.id) }
                }
            } + MenuEntry("Mostrar todos", icon = Icons.Filled.Visibility) { app.settings.update { it.copy(hiddenSystems = emptySet()) } } +
                MenuEntry("Listo") { menu = 0 }, onDismiss = { menu = 1 }, subtitle = if (s.hideEmptySystems) "Los sistemas sin juegos se ocultan solos (Ajustes › Sistemas)" else null)
        }
    }
    LaunchedEffect(entries.size, s.systemViewStyle) {
        if (entries.isNotEmpty()) runCatching {
            if (s.systemViewStyle in carouselStyles) focusers[0].requestFocus()
            else focusers[selected.coerceIn(0, entries.size - 1)].requestFocus()
        }
    }
}

@Composable
private fun SystemLogo(system: GameSystem, big: Boolean) {
    val pack = LocalLook.current.pack
    val logo = pack?.file(pack.pack.systems[system.id]?.logo)
    if (logo != null) {
        AsyncImage(model = logo, contentDescription = system.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxWidth(0.8f).height(if (big) 90.dp else 48.dp))
    } else {
        Text(
            system.shortName, color = Color.White, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            fontSize = if (big) (if (system.shortName.length > 7) 30.sp else 44.sp) else 22.sp, maxLines = 2,
        )
    }
    if (big && system.kind == SystemKind.COLLECTION) Text("Colección", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun SystemTile(e: SystemEntry, focusRequester: FocusRequester, onFocus: () -> Unit, onOpen: () -> Unit, modifier: Modifier, big: Boolean = true) {
    val color = systemColor(e.system)
    val s = LocalSettings.current
    FocusCard(modifier, onClick = onOpen, onFocus = onFocus, focusRequester = focusRequester, background = Color.Transparent) { focused ->
        Box(
            Modifier.fillMaxSize().background(Brush.linearGradient(listOf(color, color.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.6f)))),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(10.dp)) {
                SystemLogo(e.system, big)
                if (s.showGameCount) Text("${e.count} ${if (e.system.kind == SystemKind.ANDROID_APPS) "apps" else "juegos"}", color = Color.White.copy(alpha = if (focused) 1f else 0.75f), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SystemInfo(e: SystemEntry?) {
    val s = LocalSettings.current
    val p = LocalLook.current.palette
    if (e == null || !s.showSystemInfo) return
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(e.system.name, style = MaterialTheme.typography.headlineMedium, color = p.text, fontWeight = FontWeight.Bold)
        val meta = listOfNotNull(e.system.manufacturer.ifBlank { null }, e.system.year.takeIf { it > 0 }?.toString()).joinToString(" · ")
        if (meta.isNotBlank()) Text(meta, style = MaterialTheme.typography.titleMedium, color = p.textDim)
        if (e.system.description.isNotBlank()) Text(e.system.description, style = MaterialTheme.typography.bodyMedium, color = p.textDim, textAlign = TextAlign.Center)
    }
}

@Composable
private fun Carousel(entries: List<SystemEntry>, selected: Int, focusers: List<FocusRequester>, onFocus: (Int) -> Unit, onOpen: (SystemEntry) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (selected - 1).coerceAtLeast(0))
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        LazyRow(
            state = state,
            contentPadding = PaddingValues(horizontal = 80.dp, vertical = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            modifier = Modifier.fillMaxWidth().height(300.dp),
        ) {
            itemsIndexed(entries, key = { _, e -> e.system.id }) { i, e ->
                SystemTile(
                    e, focusers[i],
                    onFocus = {
                        onFocus(i)
                        scope.launch { state.animateScrollToItem((i - 1).coerceAtLeast(0)) }
                    },
                    onOpen = { onOpen(e) },
                    modifier = Modifier.fillMaxHeight().aspectRatio(0.8f),
                )
            }
        }
        SystemInfo(entries.getOrNull(selected))
    }
}

@Composable
private fun VerticalSystems(entries: List<SystemEntry>, selected: Int, focusers: List<FocusRequester>, compact: Boolean = false, onFocus: (Int) -> Unit, onOpen: (SystemEntry) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (selected - 2).coerceAtLeast(0))
    Row(Modifier.fillMaxSize()) {
        LazyColumn(
            state = state,
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 16.dp),
            modifier = Modifier.weight(if (compact) 0.45f else 0.5f).fillMaxHeight(),
        ) {
            itemsIndexed(entries, key = { _, e -> e.system.id }) { i, e ->
                SystemTile(e, focusers[i], { onFocus(i) }, { onOpen(e) }, Modifier.fillMaxWidth().height(if (compact) 64.dp else 130.dp), big = !compact)
            }
        }
        Box(Modifier.weight(0.5f).fillMaxHeight(), contentAlignment = Alignment.Center) { SystemInfo(entries.getOrNull(selected)) }
    }
}

@Composable
private fun GridSystems(entries: List<SystemEntry>, selected: Int, focusers: List<FocusRequester>, onFocus: (Int) -> Unit, onOpen: (SystemEntry) -> Unit) {
    val s = LocalSettings.current
    val state = rememberLazyGridState(initialFirstVisibleItemIndex = selected)
    LazyVerticalGrid(
        columns = GridCells.Fixed(s.gridColumns.coerceIn(2, 8)),
        state = state,
        contentPadding = PaddingValues(24.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(entries, key = { _, e -> e.system.id }) { i, e ->
            SystemTile(e, focusers[i], { onFocus(i) }, { onOpen(e) }, Modifier.fillMaxWidth().aspectRatio(1.2f), big = false)
        }
    }
}

@Composable
private fun EmptyLibrary(nav: NavHostController, found: Int, onRescan: () -> Unit) {
    val p = LocalLook.current.palette
    val s = LocalSettings.current
    if (found > 0) {
        // Hay juegos escaneados, pero los filtros (sistemas ocultos, modo infantil, solo favoritos…) los esconden todos.
        val app = LocalApp.current
        val reasons = buildList {
            if (s.hiddenSystems.isNotEmpty()) add("${s.hiddenSystems.size} sistemas ocultos en «Sistemas visibles»")
            if (s.uiMode == UiMode.KID) add("modo Infantil activo (solo juegos marcados para niños)")
            if (s.showOnlyFavorites) add("«Solo favoritos» activo")
            if (s.showOnlyScraped) add("«Solo juegos con datos» activo")
        }
        Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("Hay $found juegos, pero están ocultos", style = MaterialTheme.typography.headlineSmall, color = p.text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                if (reasons.isEmpty()) "Ningún sistema pasa los filtros actuales. Pulsa «Mostrar todo» para quitarlos."
                else "Motivo: " + reasons.joinToString("; ") + ". Pulsa «Mostrar todo» para quitarlos.",
                color = p.textDim, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = {
                    app.settings.update {
                        it.copy(
                            hiddenSystems = emptySet(), showOnlyFavorites = false, showOnlyScraped = false,
                            uiMode = if (it.uiMode == UiMode.KID) UiMode.FULL else it.uiMode,
                        )
                    }
                }) { Text("Mostrar todo") }
                OutlinedButton(onClick = onRescan) { Text("Reescanear") }
            }
        }
        return
    }
    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("Todavía no hay juegos", style = MaterialTheme.typography.headlineSmall, color = p.text, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            "Crea una carpeta por sistema dentro de ${s.romRoots.firstOrNull() ?: "tu carpeta de ROMs"} " +
                "(por ejemplo snes, megadrive, psx, gba…) y copia ahí tus juegos. Después pulsa Reescanear.",
            color = p.textDim, textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onRescan) { Text("Reescanear") }
            OutlinedButton(onClick = { nav.navigate(Routes.settings("library")) }) { Text("Carpetas de ROMs") }
        }
    }
}
