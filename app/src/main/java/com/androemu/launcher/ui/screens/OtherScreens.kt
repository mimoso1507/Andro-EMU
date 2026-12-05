package com.androemu.launcher.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.androemu.launcher.ActivityEvents
import com.androemu.launcher.data.GameQuery
import com.androemu.launcher.data.ScreensaverType
import com.androemu.launcher.input.InputAction
import com.androemu.launcher.input.InputDefaults
import com.androemu.launcher.input.InputMapper
import com.androemu.launcher.model.ANDROID_SYSTEM_ID
import com.androemu.launcher.model.Game
import com.androemu.launcher.model.MediaType
import com.androemu.launcher.ui.Routes
import com.androemu.launcher.ui.components.GameArt
import com.androemu.launcher.ui.components.LocalApp
import com.androemu.launcher.ui.components.LocalSettings
import com.androemu.launcher.ui.theme.LocalLook
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------------------------------
// Scraper
// ---------------------------------------------------------------------------------------------
@Composable
fun ScraperScreen(nav: NavHostController, systemId: String?) {
    val app = LocalApp.current
    val s = LocalSettings.current
    val lib by app.library.state.collectAsStateWithLifecycle()
    val progress by app.scraper.progress.collectAsStateWithLifecycle()
    var target by remember { mutableStateOf(systemId ?: "") }

    val targets = listOf("" to "Todos los sistemas", "@favorites" to "Solo favoritos") +
        lib.systems.filter { (lib.games[it.id]?.size ?: 0) > 0 }.map { it.id to "${it.name} (${lib.games[it.id]?.size})" }

    fun selectedGames(): List<Game> = when (target) {
        "" -> lib.allGames()
        "@favorites" -> lib.allGames().filter { it.favorite }
        else -> GameQuery.visibleGames(lib, s, target)
    }

    val items = buildList {
        if (progress.running || progress.total > 0) {
            add(SettingItem.Info("Progreso", "${progress.done}/${progress.total} · ✓ ${progress.found} · ✗ ${progress.failed}"))
            if (progress.current.isNotBlank()) add(SettingItem.Info("Ahora", progress.current))
        }
        if (progress.running) add(SettingItem.Action("Cancelar", icon = Icons.Filled.Cancel) { app.scraper.cancel() })
        else {
            add(SettingItem.Choice("Qué scrapear", target, targets) { target = it })
            add(SettingItem.Info("Fuente ROMs / apps", "${s.scraperSource.label} / ${s.appScraperSource.label}"))
            add(SettingItem.Info("Medios", s.scrapeMedia.joinToString { it.label }.ifBlank { "ninguno" }))
            add(SettingItem.Toggle("Solo juegos sin datos", s.scrapeOnlyMissing) { v -> app.settings.update { it.copy(scrapeOnlyMissing = v) } })
            add(SettingItem.Action("Empezar", "${selectedGames().size} juegos", Icons.Filled.CloudDownload) { app.scraper.start(selectedGames()) })
        }
        add(SettingItem.Action("Opciones y credenciales del scraper", icon = Icons.Filled.Settings) { nav.navigate(Routes.settings("scraperSettings")) })
        if (progress.log.isNotEmpty()) {
            add(SettingItem.Header("Registro"))
            progress.log.takeLast(40).reversed().forEach { add(SettingItem.Info("", it)) }
        }
    }
    SettingsList("Scraper", items, onBack = { nav.popBackStack() },
        subtitle = if (target == ANDROID_SYSTEM_ID) "Apps Android: usa SteamGridDB o IGDB" else null)
}

// ---------------------------------------------------------------------------------------------
// Reasignación de botones
// ---------------------------------------------------------------------------------------------
@Composable
fun ControllerScreen(nav: NavHostController) {
    val app = LocalApp.current
    val s = LocalSettings.current
    var capturing by remember { mutableStateOf<InputAction?>(null) }
    val effective = InputMapper.effectiveMap(s.keyMap)

    DisposableEffect(Unit) { onDispose { app.input.capture = null } }

    val items = buildList {
        add(SettingItem.Info("Pulsa una acción y después el botón que quieras asignarle", ""))
        if (capturing != null) add(SettingItem.Info("Esperando botón para", capturing!!.label))
        InputAction.entries.forEach { a ->
            val keys = effective[a].orEmpty().joinToString(" / ") { InputDefaults.keyName(it) }
            add(SettingItem.Action(a.label, detail = keys.ifBlank { "—" }, icon = Icons.Filled.Gamepad) {
                capturing = a
                app.input.capture = { code ->
                    app.settings.update { st ->
                        val map = InputMapper.effectiveMap(st.keyMap).mapValues { (_, v) -> v - code }.toMutableMap()
                        map[a] = listOf(code) + (map[a].orEmpty())
                        st.copy(keyMap = map.mapValues { (_, v) -> v.distinct().take(4) })
                    }
                    capturing = null
                }
            })
        }
        add(SettingItem.Header("Avanzado"))
        add(SettingItem.Toggle("Intercambiar A y B", s.swapAcceptBack) { v -> app.settings.update { it.copy(swapAcceptBack = v) } })
        add(SettingItem.Action("Restablecer por defecto") { app.settings.update { it.copy(keyMap = emptyMap()) } })
    }
    SettingsList("Mandos y botones", items, onBack = { app.input.capture = null; nav.popBackStack() },
        subtitle = "Las flechas / cruceta siempre navegan")
}

// ---------------------------------------------------------------------------------------------
// Edición de metadatos
// ---------------------------------------------------------------------------------------------
@Composable
fun GameEditScreen(nav: NavHostController, gameId: String) {
    val app = LocalApp.current
    val lib by app.library.state.collectAsStateWithLifecycle()
    val g = lib.findGame(gameId)
    if (g == null) {
        SettingsList("Juego no encontrado", listOf(SettingItem.Info("Id", gameId)), onBack = { nav.popBackStack() })
        return
    }
    fun upd(field: String, block: (Game) -> Game) = app.library.updateGame(g.id) { block(it).copy(lockedFields = it.lockedFields + field) }
    // Elegir cualquier medio con el navegador de archivos: se copia y se renombra con el nombre del juego.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var pendingType by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<MediaType?>(null) }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        val type = pendingType ?: return@rememberLauncherForActivityResult
        pendingType = null
        if (uri != null) scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val r = runCatching { app.scraper.importMedia(g, type, uri, app.settings.current) }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                android.widget.Toast.makeText(ctx, r.fold({ "${type.label} guardada como ${it.name}" }, { "No se pudo copiar: ${it.message}" }), android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    val items = listOf(
        SettingItem.TextValue("Nombre", g.name) { v -> upd("name") { it.copy(name = v) } },
        SettingItem.TextValue("Descripción", g.description) { v -> upd("description") { it.copy(description = v) } },
        SettingItem.TextValue("Desarrollador", g.developer) { v -> upd("developer") { it.copy(developer = v) } },
        SettingItem.TextValue("Editor", g.publisher) { v -> upd("publisher") { it.copy(publisher = v) } },
        SettingItem.TextValue("Género", g.genre) { v -> upd("genre") { it.copy(genre = v) } },
        SettingItem.TextValue("Jugadores", g.players) { v -> upd("players") { it.copy(players = v) } },
        SettingItem.TextValue("Año", if (g.releaseYear > 0) g.releaseYear.toString() else "", numeric = true) { v ->
            upd("releaseYear") { it.copy(releaseYear = v.toIntOrNull() ?: 0) }
        },
        SettingItem.Slider("Valoración", g.rating * 5f, 0f, 5f, 0.5f, { "%.1f★".format(it) }) { v -> upd("rating") { it.copy(rating = v / 5f) } },
        SettingItem.Toggle("Favorito", g.favorite) { v -> app.library.updateGame(g.id) { it.copy(favorite = v) } },
        SettingItem.Toggle("Oculto", g.hidden) { v -> app.library.updateGame(g.id) { it.copy(hidden = v) } },
        SettingItem.Toggle("Apto para niños", g.kidGame) { v -> app.library.updateGame(g.id) { it.copy(kidGame = v) } },
        SettingItem.Header("Medios (elige un archivo para cambiarlo)"),
        *MediaType.entries.map { t ->
            SettingItem.Action(t.label, g.media[t]?.substringAfterLast('/') ?: "Sin archivo · elegir…") {
                pendingType = t
                picker.launch(if (t == MediaType.VIDEO) "video/*" else "image/*")
            }
        }.toTypedArray(),
        SettingItem.Action("Borrar medios de este juego") { app.library.updateGame(g.id) { it.copy(media = emptyMap()) } },
        SettingItem.Action("Desbloquear campos editados", "${g.lockedFields.size} campos protegidos frente al scraper") {
            app.library.updateGame(g.id) { it.copy(lockedFields = emptySet()) }
        },
        SettingItem.Action("Restablecer estadísticas") { app.library.updateGame(g.id) { it.copy(playCount = 0, lastPlayed = 0) } },
        SettingItem.Info("Archivo", g.path),
    )
    SettingsList("Editar: ${g.name}", items, onBack = { nav.popBackStack() })
}

// ---------------------------------------------------------------------------------------------
// Salvapantallas
// ---------------------------------------------------------------------------------------------
@Composable
fun Screensaver() {
    val app = LocalApp.current
    val s = LocalSettings.current
    val p = LocalLook.current.palette
    val last by ActivityEvents.lastInteraction.collectAsState()
    var active by remember { mutableStateOf(false) }

    LaunchedEffect(last, s.screensaverEnabled, s.screensaverMinutes) {
        active = false
        ActivityEvents.screensaverActive = false
        if (!s.screensaverEnabled) return@LaunchedEffect
        val wait = s.screensaverMinutes * 60_000L - (System.currentTimeMillis() - last)
        if (wait > 0) delay(wait)
        active = true
        ActivityEvents.screensaverActive = true
    }
    if (!active) return

    val lib by app.library.state.collectAsStateWithLifecycle()
    val pool = remember(lib, s.screensaverFavoritesOnly) {
        lib.allGames().filter { !s.screensaverFavoritesOnly || it.favorite }.filter { !it.hidden }
            .filter { it.media.containsKey(MediaType.BOX_FRONT) || it.media.containsKey(MediaType.SCREENSHOT) || it.isAndroidApp }
    }
    var current by remember { mutableStateOf(pool.randomOrNull()) }
    LaunchedEffect(pool, s.screensaverInterval) {
        while (true) { delay(s.screensaverInterval * 1000L); current = pool.randomOrNull() }
    }
    val type = if (pool.isEmpty() && (s.screensaverType == ScreensaverType.SLIDESHOW || s.screensaverType == ScreensaverType.RANDOM_INFO)) ScreensaverType.DIM else s.screensaverType

    Box(
        Modifier.fillMaxSize().background(
            when (type) {
                ScreensaverType.DIM -> Color.Black.copy(alpha = 0.75f)
                else -> Color.Black
            }
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (type == ScreensaverType.SLIDESHOW || type == ScreensaverType.RANDOM_INFO) {
            Crossfade(current, label = "screensaver") { g ->
                if (g != null) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxSize()) {
                    val mt = if (type == ScreensaverType.SLIDESHOW && g.media.containsKey(MediaType.SCREENSHOT)) MediaType.SCREENSHOT else MediaType.BOX_FRONT
                    GameArt(
                        g, mt,
                        Modifier.fillMaxWidth(if (mt == MediaType.SCREENSHOT) 0.75f else 0.3f).aspectRatio(if (mt == MediaType.SCREENSHOT) 4f / 3f else 0.75f)
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    if (s.screensaverShowInfo) {
                        Spacer(Modifier.height(16.dp))
                        Text(g.name, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(lib.system(g.systemId)?.name ?: "", color = Color.White.copy(alpha = 0.7f))
                        if (type == ScreensaverType.RANDOM_INFO && g.description.isNotBlank()) {
                            Text(g.description, color = Color.White.copy(alpha = 0.7f), maxLines = 3, modifier = Modifier.fillMaxWidth(0.6f).padding(top = 8.dp))
                        }
                    }
                }
            }
        }
        if (type == ScreensaverType.DIM) Text("Pulsa cualquier botón", color = p.textDim)
    }
}
