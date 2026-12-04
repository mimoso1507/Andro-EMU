package com.androemu.launcher.ui.screens

import com.androemu.launcher.data.retroarchAllowed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import com.androemu.launcher.data.BuiltInEmulators
import com.androemu.launcher.data.Multitap
import com.androemu.launcher.data.PlayerAssign
import com.androemu.launcher.data.RaCatalog
import com.androemu.launcher.data.RaProfile
import com.androemu.launcher.data.RetroArchConfig
import com.androemu.launcher.model.GameSystem
import com.androemu.launcher.model.SystemKind
import kotlinx.coroutines.launch

/** Valores de partida para la X5 Pro (RK3588S + Mali-G610). */
private object X5Pro {
    val global = RaProfile(
        cfg = mapOf(
            "video_driver" to "vulkan", "video_threaded" to "false", "video_vsync" to "true", "aspect_ratio_index" to "22",
            "audio_latency" to "64", "input_menu_toggle_gamepad_combo" to "2", "input_quit_gamepad_combo" to "7",
            "input_autodetect_enable" to "true", "input_overlay_enable" to "false", "pause_nonactive" to "true", "autosave_interval" to "10",
        ),
    )
    val systems: Map<String, RaProfile> = mapOf(
        "psx" to RaProfile(resolution = 4, coreOptions = mapOf("swanstation_GPU_PGXPEnable" to "true")),
        "n64" to RaProfile(resolution = 2),
        "dreamcast" to RaProfile(resolution = 3),
        "psp" to RaProfile(resolution = 3),
        "gc" to RaProfile(resolution = 2),
        "wii" to RaProfile(resolution = 1),
    )
}

private val resolutionLabels = mapOf(1 to "Nativa", 2 to "2x", 3 to "3x", 4 to "4x")

/** "k=v; k2=v2" <-> mapa. */
private fun parseKv(text: String): Map<String, String> = text.split(';', '\n').mapNotNull { part ->
    val k = part.substringBefore('=').trim()
    val v = part.substringAfter('=', "").trim().trim('"')
    if (k.isEmpty() || '=' !in part) null else k to v
}.toMap()

private fun kvText(m: Map<String, String>) = m.entries.joinToString("; ") { "${it.key}=${it.value}" }

/**
 * Elementos comunes a la página global y a la de cada consola.
 * [parent] es el perfil global cuando se edita una consola (para mostrar qué hereda).
 */
private fun profileItems(
    prof: RaProfile,
    parent: RaProfile?,
    cores: List<String>,
    update: ((RaProfile) -> RaProfile) -> Unit,
): List<SettingItem> = buildList {
    val inheritLabel = if (parent == null) "Por defecto (lo de RetroArch)" else "Por defecto"
    fun inherited(key: String): String =
        if (parent == null) "" else " · ahora: " + RaCatalog.label(key, parent.cfg[key]).let { if (it == "Por defecto") "lo de RetroArch" else it }

    add(SettingItem.Header("Pantalla"))
    val resInherit = parent?.resolution?.let { " · ahora: ${resolutionLabels[it]}" } ?: ""
    val resSupported = parent == null || RaCatalog.supportsResolution(cores)
    add(SettingItem.Choice<Int?>(
        "Resolución interna", prof.resolution,
        listOf<Pair<Int?, String>>(null to inheritLabel) + resolutionLabels.map { (k, v) -> k to v },
        if (resSupported) "Más alta = más nítido y más exigente. Usa 3x–4x solo en consolas ligeras$resInherit"
        else "Los cores de esta consola no admiten cambiarla desde aquí",
    ) { v -> update { it.copy(resolution = v) } })

    RaCatalog.sections.forEach { section ->
        if (section != "Vídeo") add(SettingItem.Header(section))
        // En cada consola el número de jugadores está en la sección Multijugador.
        RaCatalog.all.filter { it.section == section && !(parent != null && it.key == "input_max_users") }.forEach { opt ->
            add(SettingItem.Choice<String?>(
                opt.label, prof.cfg[opt.key],
                listOf<Pair<String?, String>>(null to inheritLabel) + opt.options.map { it.first to it.second },
                listOfNotNull(opt.desc, inherited(opt.key).removePrefix(" · ").ifBlank { null }).joinToString(" · ").ifBlank { null },
            ) { v -> update { p -> p.copy(cfg = if (v == null) p.cfg - opt.key else p.cfg + (opt.key to v)) } })
        }
    }

    add(SettingItem.Header("Avanzado (todas las opciones de RetroArch)"))
    val known = RaCatalog.all.map { it.key }.toSet()
    val extra = prof.cfg.filterKeys { it !in known }
    add(SettingItem.TextValue(
        "Otras claves de retroarch.cfg", kvText(extra),
        "Cualquier opción de retroarch.cfg, separadas por punto y coma. Ej.: video_frame_delay=4; rewind_buffer_size=50",
    ) { text ->
        val parsed = parseKv(text)
        update { p -> p.copy(cfg = p.cfg.filterKeys { it in known } + parsed) }
    })
    add(SettingItem.TextValue(
        "Opciones del core", kvText(prof.coreOptions),
        "Clave=valor tal como aparecen en el .opt del core. Ej.: dolphin_widescreen_hack=enabled",
    ) { text -> update { it.copy(coreOptions = parseKv(text)) } })
}

internal fun retroarchGlobalPage(c: PageCtx): List<SettingItem> = with(c) {
    buildList {
        add(SettingItem.Header("Funcionamiento"))
        add(SettingItem.Toggle(
            "Aplicar ajustes de Andro-EMU", s.raGenerateConfig,
            "Al lanzar un juego se crea un .cfg que carga tu retroarch.cfg y encima aplica lo elegido aquí. Tu configuración de RetroArch no se modifica.",
        ) { v -> set { it.copy(raGenerateConfig = v) } })
        add(SettingItem.TextValue(
            "retroarch.cfg base", s.raBaseConfig,
            "%RAPKG% = paquete de RetroArch. Cámbialo si guardas la configuración en otra carpeta.",
        ) { v -> set { it.copy(raBaseConfig = v.ifBlank { RetroArchConfig.defaultBase("%RAPKG%") }) } })
        add(SettingItem.Action("Ajustes recomendados X5 Pro", "Vulkan, combos de menú/salida y resolución por consola (RK3588S)") {
            set { it.copy(raGlobal = X5Pro.global, raSystems = X5Pro.systems.mapValues { (k, v) -> (it.raSystems[k] ?: RaProfile()).copy(resolution = v.resolution, coreOptions = (it.raSystems[k]?.coreOptions ?: emptyMap()) + v.coreOptions) } + it.raSystems.filterKeys { k -> k !in X5Pro.systems }) }
            toast("Aplicados. Puedes cambiar cualquier valor después.")
        })
        add(SettingItem.Action("Ajustes por consola", "Lo de cada consola manda sobre esto", Icons.Filled.Tune) { go("consoles") })
        add(SettingItem.Action("Jugadores y mandos", s.playerAssign.label, Icons.Filled.Gamepad) { go("players") })
        add(SettingItem.Action("Teclas rápidas (hotkeys)", if (s.hotkeysEnabled) "Activadas · ${RaCatalog.buttonLabel(s.hotkeyButton)} + botón" else "Desactivadas", Icons.Filled.Gamepad) { go("hotkeys") })
        addAll(profileItems(s.raGlobal, null, emptyList()) { f -> set { it.copy(raGlobal = f(it.raGlobal)) } })
        add(SettingItem.Action("Restablecer todo a lo de RetroArch") { set { it.copy(raGlobal = RaProfile()) } })
    }
}

internal fun consolesPage(c: PageCtx): List<SettingItem> = with(c) {
    buildList {
        add(SettingItem.Info("Lo que no cambies en una consola usa \"Por defecto\"", "Se edita en RetroArch: Por defecto"))
        val withGames = lib.systems.filter { it.kind == SystemKind.ROMS }
            .sortedByDescending { (lib.games[it.id]?.size ?: 0) > 0 }
        withGames.forEach { sys ->
            val n = lib.games[sys.id]?.size ?: 0
            val custom = s.raSystems[sys.id]?.isEmpty == false
            add(SettingItem.Action(sys.name, "$n juegos" + if (custom) " · ajustes propios" else "", detail = if (custom) "●" else null) {
                go("system:${sys.id}")
            })
        }
    }
}

internal fun systemPageTitle(c: PageCtx, id: String): String = "Ajustes de " + (c.lib.system(id)?.name ?: id)

internal fun systemPage(c: PageCtx, id: String): List<SettingItem> = with(c) {
    val sys: GameSystem = lib.system(id) ?: return listOf(SettingItem.Info("Sistema no encontrado", id))
    val prof = s.raSystems[id] ?: RaProfile()
    fun upd(f: (RaProfile) -> RaProfile) = set { st ->
        val np = f(st.raSystems[id] ?: RaProfile())
        st.copy(raSystems = if (np.isEmpty) st.raSystems - id else st.raSystems + (id to np))
    }
    buildList {
        val options = BuiltInEmulators.forSystem(sys, lib.customEmulators, s.retroarchAllowed(sys.id))
        add(SettingItem.Header("Emulador"))
        val labels = listOf<Pair<String?, String>>(null to "Automático") + options.map { e ->
            e.id to (e.name + if (app.launcher.isInstalled(e, s)) " ✓" else "")
        }
        add(SettingItem.Choice(sys.name, s.systemEmulator[sys.id], labels, "✓ = instalado") { v ->
            set { it.copy(systemEmulator = if (v == null) it.systemEmulator - sys.id else it.systemEmulator + (sys.id to v)) }
        })
        val chosen = s.systemEmulator[sys.id]?.let { cid -> options.firstOrNull { it.id == cid } }
        if (sys.id == "ps2") {
            add(SettingItem.Header("Multijugador"))
            add(SettingItem.Info("Multitap de PS2 (puerto 1, 2 o ambos)",
                "NetherSX2 no deja que otra app le cambie los ajustes, así que se elige dentro del emulador: Ajustes › Controladores (Controller Settings) › Multitap. " +
                    "Puerto 1 = jugadores 1 a 4 en el puerto 1; Puerto 2 = jugadores 1, 2 a 5; Ambos = hasta 8. Luego asigna cada mando a su puerto (1A, 1B, 1C…) en ese mismo menú."))
        }
        if (sys.retroarchCores.isEmpty()) {
            add(SettingItem.Info("Sin core de RetroArch", "Este sistema usa un emulador aparte: se configura dentro del emulador (ver el paquete de configuraciones)."))
            return@buildList
        }
        if (chosen != null && chosen.core == null) {
            add(SettingItem.Info("Emulador aparte elegido", "Estos ajustes solo se aplican al lanzar con RetroArch."))
        }
        val core = chosen?.core ?: sys.retroarchCores.first()

        add(SettingItem.Header("Multijugador"))
        val gUsers = s.raGlobal.cfg["input_max_users"]
        add(SettingItem.Choice<String?>(
            "Jugadores", prof.cfg["input_max_users"],
            listOf<Pair<String?, String>>(null to "Por defecto" + (gUsers?.let { " ($it)" } ?: "")) +
                (1..RetroArchConfig.MAX_PLAYERS).map { "$it" to if (it == 1) "1 (un jugador)" else "Hasta $it" },
            "Cuántos mandos lee RetroArch en esta consola. El juego tiene que admitirlos.",
        ) { v -> upd { p -> p.copy(cfg = if (v == null) p.cfg - "input_max_users" else p.cfg + ("input_max_users" to v)) } })
        val taps = RaCatalog.multitapChoices(sys.id)
        if (taps.isNotEmpty()) {
            add(SettingItem.Choice<Multitap?>(
                "Multitap", prof.multitap,
                listOf<Pair<Multitap?, String>>(null to "Por defecto (desactivado)") + taps.map { it to it.label },
                if (sys.id == "psx") "Puerto 1 o 2: hasta 5 jugadores · Ambos: hasta 8. Actívalo solo en juegos que lo admiten (CTR, Crash Bash…): en otros puede que el mando no responda."
                else "Super Multitap en el puerto 2: hasta 5 jugadores (Bomberman, Secret of Mana…).",
            ) { v -> upd { p -> p.copy(multitap = v) } })
        }

        add(SettingItem.Header("Tipo de mando"))
        val devs = RaCatalog.devicesFor(sys.id, core)
        if (devs.size > 1) {
            (1..4).forEach { port ->
                val global = s.raGlobal.devices[port]
                add(SettingItem.Choice<Int?>(
                    "Jugador $port", prof.devices[port],
                    listOf<Pair<Int?, String>>(null to "Por defecto" + (global?.let { g -> " (${devs.firstOrNull { it.id == g }?.label ?: g})" } ?: "")) +
                        devs.map { it.id to it.label },
                    if (sys.id == "wii") "Wiimote horizontal = juegos de NES/estilo clásico; + Nunchuk = mayoría de juegos 3D" else null,
                ) { v -> upd { p -> p.copy(devices = if (v == null) p.devices - port else p.devices + (port to v)) } })
            }
        } else add(SettingItem.Info("Mando", devs.firstOrNull()?.label ?: "RetroPad"))

        addAll(profileItems(prof, s.raGlobal, sys.retroarchCores) { f -> upd(f) })
        add(SettingItem.Action("Volver todo a \"Por defecto\"") { set { it.copy(raSystems = it.raSystems - id) } })
    }
}

internal fun playersPage(c: PageCtx): List<SettingItem> = with(c) {
    val pads = RetroArchConfig.connectedPads()
    buildList {
        add(choice("Asignación de mandos", s.playerAssign, PlayerAssign.entries, { it.label }) { v -> set { it.copy(playerAssign = v) } })
        if (s.playerAssign == PlayerAssign.AUTO) {
            add(SettingItem.Info("Automático", "El primer mando conectado es J1, el segundo J2… igual que en RetroArch."))
        } else {
            add(SettingItem.Info("Manual", "RetroArch dará preferencia a ese mando para ese jugador. Si no está conectado, se usa el orden de conexión."))
            (1..RetroArchConfig.MAX_PLAYERS).forEach { p ->
                val cur = s.playerDevices[p]
                val opts = listOf<Pair<String?, String>>(null to "Sin asignar") +
                    pads.map { it.descriptor to it.name } +
                    (if (cur != null && pads.none { it.descriptor == cur }) listOf(cur to "${cur.substringAfter(' ')} (desconectado)") else emptyList())
                add(SettingItem.Choice("Jugador $p", cur, opts) { v ->
                    set { it.copy(playerDevices = if (v == null) it.playerDevices - p else it.playerDevices + (p to v)) }
                })
            }
        }
        add(SettingItem.Header("Mandos conectados ahora (${pads.size})"))
        if (pads.isEmpty()) add(SettingItem.Info("Ningún mando detectado", "Empareja mandos en Mandos Bluetooth"))
        pads.forEachIndexed { i, pad -> add(SettingItem.Info("${i + 1}. ${pad.name}", pad.descriptor.substringBefore(' '))) }
        add(SettingItem.Action("Actualizar lista", icon = Icons.Filled.Refresh) { toast("${RetroArchConfig.connectedPads().size} mandos conectados") })
        add(SettingItem.Info("Nota", "Requiere RetroArch 1.17 o posterior (reserva de mandos)."))
    }
}

internal fun netplayPage(c: PageCtx): List<SettingItem> = with(c) {
    val ips = com.androemu.launcher.launch.Netplay.localIps()
    buildList {
        add(SettingItem.Info("IP de esta BOX", ips.joinToString().ifBlank { "Sin red" }))
        add(SettingItem.TextValue("Tu nombre en la partida", s.netplayNick) { v -> set { it.copy(netplayNick = v.take(30)) } })
        add(SettingItem.TextValue("Puerto", "${s.netplayPort}", numeric = true) { v -> v.toIntOrNull()?.takeIf { it in 1024..65535 }?.let { p -> set { it.copy(netplayPort = p) } } })
        add(SettingItem.TextValue("Contraseña (opcional)", s.netplayPassword, "Vacía = sin contraseña", password = true) { v -> set { it.copy(netplayPassword = v) } })
        add(SettingItem.Slider("Jugadores", s.netplayPlayers.toFloat(), 2f, RetroArchConfig.MAX_PLAYERS.toFloat(), 1f, desc = "PS1: con 3–5 se activa el multitap en el puerto 1 y con 6–8 en ambos. SNES: con 3–5, Super Multitap") { v -> set { it.copy(netplayPlayers = v.toInt()) } })
        add(SettingItem.Toggle("Activar anfitrión automáticamente", s.netplayAutoHost,
            "Envía la orden a RetroArch al arrancar el juego. Si no funciona: menú de RetroArch › Netplay › Hospedar") { v -> set { it.copy(netplayAutoHost = v) } })
        add(SettingItem.Slider("Esperar antes de activar (s)", s.netplayHostDelaySec.toFloat(), 3f, 30f, 1f, desc = "Súbelo si el juego tarda en cargar") { v -> set { it.copy(netplayHostDelaySec = v.toInt()) } })
        add(SettingItem.Header("Core fijo para Netplay"))
        add(SettingItem.Info("Todos deben usar el mismo core", "Las laptops y el celular deben tener este mismo core descargado"))
        lib.systems.filter { it.kind == SystemKind.ROMS && it.retroarchCores.isNotEmpty() && (lib.games[it.id]?.isNotEmpty() == true) }.forEach { sys ->
            val def = com.androemu.launcher.launch.Netplay.coreFor(s.copy(netplayCores = s.netplayCores - sys.id), sys)
            add(SettingItem.Choice<String?>(sys.name, s.netplayCores[sys.id],
                listOf<Pair<String?, String>>(null to "Recomendado ($def)") + sys.retroarchCores.map { it to it }) { v ->
                set { it.copy(netplayCores = if (v == null) it.netplayCores - sys.id else it.netplayCores + (sys.id to v)) }
            })
        }
        add(SettingItem.Action("Crear kit general", "Guía + enlaces oficiales en netplay-kit.zip") {
            scope.launch {
                val r = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    runCatching { com.androemu.launcher.launch.Netplay.writeKit(context, s, null, null) }
                }
                toast(r.fold({ "Kit creado: ${it.absolutePath}" }, { "Error: ${it.message}" }))
            }
        })
    }
}

internal fun biosPage(c: PageCtx): List<SettingItem> = with(c) {
    val withGames = lib.systems.filter { (lib.games[it.id]?.size ?: 0) > 0 }.map { it.id }.toSet()
    val results = com.androemu.launcher.data.BiosCatalog.check(s, null)
    buildList {
        add(SettingItem.Info("Andro-EMU no descarga BIOS", "Cópialas de tu propia consola. Aquí se comprueba que el MD5 sea el correcto."))
        add(SettingItem.TextValue("Carpetas donde buscar", s.biosDirs.joinToString(";"), "Separadas por ; (también se mira <config>/bios y <ROMs>/bios)") { v ->
            set { it.copy(biosDirs = v.split(';').map { d -> d.trim() }.filter { d -> d.isNotEmpty() }) }
        })
        val bySystem = results.groupBy { it.bios.systemId }.toList().sortedByDescending { it.first in withGames }
        bySystem.forEach { (sysId, list) ->
            add(SettingItem.Header((lib.system(sysId)?.name ?: sysId) + if (sysId in withGames) "" else " (sin juegos)"))
            list.forEach { r ->
                val mark = when (r.status) {
                    com.androemu.launcher.data.BiosStatus.OK, com.androemu.launcher.data.BiosStatus.FOUND -> "✓"
                    com.androemu.launcher.data.BiosStatus.WRONG_MD5 -> "⚠"
                    com.androemu.launcher.data.BiosStatus.MISSING -> if (r.bios.required) "✗" else "–"
                }
                add(SettingItem.Info("$mark ${r.bios.file}", r.status.label + (if (r.bios.required) " · obligatoria" else " · opcional") + " · ${r.bios.note}" + (r.path?.let { "\n$it" } ?: "\nMD5: ${r.bios.md5.ifBlank { "-" }}")))
            }
        }
        com.androemu.launcher.data.BiosCatalog.all.filter { it.file.startsWith("(") || it.systemId in setOf("ps3", "switch") }.forEach {
            add(SettingItem.Info("${lib.system(it.systemId)?.shortName ?: it.systemId}: ${it.file}", it.note))
        }
    }
}

internal fun themeEditorPage(c: PageCtx): List<SettingItem> = with(c) {
    fun mark() = set { it.copy(themePack = "", themeName = if (it.themeName.endsWith("*")) it.themeName else it.themeName + "*") }
    fun edit(block: (com.androemu.launcher.data.AppSettings) -> com.androemu.launcher.data.AppSettings) { set(block); mark() }
    val pal = com.androemu.launcher.ui.theme.Palettes.byId(s.themeId)
    fun hex(c: androidx.compose.ui.graphics.Color) = "#%06X".format(0xFFFFFF and c.value.shr(32).toInt())
    val colorKeys = listOf(
        "background" to ("Fondo" to pal.background), "background2" to ("Fondo 2 (degradado)" to pal.background2),
        "surface" to ("Paneles" to pal.surface), "surfaceHigh" to ("Paneles resaltados" to pal.surfaceHigh),
        "primary" to ("Acento principal" to pal.primary), "secondary" to ("Acento secundario" to pal.secondary),
        "text" to ("Texto" to pal.text), "textDim" to ("Texto secundario" to pal.textDim), "focus" to ("Borde de foco" to pal.focus),
    )
    buildList {
        add(SettingItem.Info("Tema actual", s.themeName))
        add(SettingItem.Header("Colores"))
        add(SettingItem.Choice("Paleta base", s.themeId, com.androemu.launcher.ui.theme.Palettes.all.map { it.id to it.name }) { v -> edit { it.copy(themeId = v) } })
        colorKeys.forEach { (key, info) ->
            val (label, def) = info
            add(SettingItem.TextValue(label, s.customColors[key] ?: "", "#RRGGBB · vacío = ${hex(def)}") { v ->
                edit { st -> st.copy(customColors = if (v.isBlank()) st.customColors - key else st.customColors + (key to v.trim())) }
            })
        }
        add(SettingItem.Header("Letra"))
        add(choice("Tipo de letra", s.uiFont, com.androemu.launcher.data.UiFont.entries, { it.label }) { v -> edit { it.copy(uiFont = v) } })
        add(SettingItem.Slider("Tamaño de letra", s.fontScale, 0.7f, 1.6f, 0.05f, { "x%.2f".format(it) }) { v -> edit { it.copy(fontScale = v) } })
        add(SettingItem.Header("Lista de juegos"))
        add(choice("Vista de juegos", s.gameViewStyle, com.androemu.launcher.data.GameViewStyle.entries, { it.label }) { v -> edit { it.copy(gameViewStyle = v) } })
        add(choice("Vista de sistemas", s.systemViewStyle, com.androemu.launcher.data.SystemViewStyle.entries, { it.label }) { v -> edit { it.copy(systemViewStyle = v) } })
        add(SettingItem.Slider("Ancho de la lista (vista con detalles)", s.listWidth, 0.25f, 0.7f, 0.02f, { "${(it * 100).toInt()}%" }) { v -> edit { it.copy(listWidth = v) } })
        add(SettingItem.Slider("Tamaño de carátulas en carrusel", s.carouselSize.toFloat(), 180f, 520f, 20f, { "${it.toInt()} dp" }) { v -> edit { it.copy(carouselSize = v.toInt()) } })
        add(SettingItem.Slider("Columnas de la cuadrícula", s.gridColumns.toFloat(), 2f, 10f, 1f) { v -> edit { it.copy(gridColumns = v.toInt()) } })
        add(choice("Forma de las carátulas", s.coverAspect, com.androemu.launcher.data.CoverAspect.entries, { it.label }) { v -> edit { it.copy(coverAspect = v) } })
        add(choice("Alto de las filas", s.listDensity, com.androemu.launcher.data.ListDensity.entries, { it.label }) { v -> edit { it.copy(listDensity = v) } })
        add(SettingItem.Header("Imagen y vídeo del detalle"))
        add(SettingItem.Slider("Tamaño de imagen/vídeo", s.mediaSize, 0.3f, 0.85f, 0.05f, { "${(it * 100).toInt()}%" }) { v -> edit { it.copy(mediaSize = v) } })
        add(SettingItem.Toggle("Reproducir vídeo del juego", s.showVideoInDetail) { v -> edit { it.copy(showVideoInDetail = v) } })
        add(SettingItem.Slider("Esperar antes del vídeo", s.videoDelayMs.toFloat(), 0f, 5000f, 250f, { "%.1f s".format(it / 1000f) }) { v -> set { it.copy(videoDelayMs = v.toInt()) } })
        add(SettingItem.Toggle("Vídeo sin sonido", s.videoMuted) { v -> set { it.copy(videoMuted = v) } })
        add(SettingItem.Header("Formas y movimiento"))
        add(SettingItem.Slider("Redondeo de esquinas", s.cornerRadius.toFloat(), 0f, 32f, 2f) { v -> edit { it.copy(cornerRadius = v.toInt()) } })
        add(SettingItem.Slider("Zoom al enfocar", s.focusScale, 1f, 1.2f, 0.02f, { "x%.2f".format(it) }) { v -> edit { it.copy(focusScale = v) } })
        add(choice("Fondo", s.backgroundStyle, com.androemu.launcher.data.BackgroundStyle.entries, { it.label }) { v -> edit { it.copy(backgroundStyle = v) } })
        add(SettingItem.Slider("Oscurecer fondo", s.backgroundDim, 0f, 0.95f, 0.05f, { "${(it * 100).toInt()}%" }) { v -> edit { it.copy(backgroundDim = v) } })
        add(choice("Transición", s.transitionStyle, com.androemu.launcher.data.TransitionStyle.entries, { it.label }) { v -> edit { it.copy(transitionStyle = v) } })
        add(SettingItem.Header("Guardar y compartir"))
        val baseName = s.themeName.removeSuffix("*")
        add(SettingItem.TextValue("Guardar como…", "", "Escribe un nombre: se guarda en ${s.configDir}/themes") { v ->
            if (v.isNotBlank()) runCatching { app.themes.saveCurrent(s, v.trim()) }
                .onSuccess { dir -> set { it.copy(themeName = v.trim(), themePack = dir.name) }; toast("Tema \"${v.trim()}\" guardado") }
                .onFailure { toast("No se pudo guardar: ${it.message}") }
        })
        add(SettingItem.Action("Exportar tema actual (.zip)", "Se guarda en Descargas") {
            runCatching { app.themes.exportZip(s, baseName) }
                .onSuccess { toast("Exportado: ${it.absolutePath}") }.onFailure { toast("No se pudo exportar: ${it.message}") }
        })
        add(SettingItem.Action("Importar tema", "Desde un .zip o theme.json") { pickThemeFile() })
        add(SettingItem.Action("Deshacer cambios", "Vuelve al tema de serie \"Neón nocturno\"") {
            com.androemu.launcher.ui.theme.BuiltInThemes.all.first().let { (n, l) -> set { l.applyTo(it, n).copy(themePack = "") } }
        })
    }
}

internal fun installPage(c: PageCtx): List<SettingItem> = with(c) {
    fun openSource(src: com.androemu.launcher.data.EmulatorSource) {
        val play = src.play
        val intent = when {
            play != null -> android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$play"))
            src.web != null -> android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(src.web))
            else -> null
        } ?: return toast("No hay enlace oficial para este emulador")
        runCatching { context.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure {
            val web = src.web ?: play?.let { "https://play.google.com/store/apps/details?id=$it" }
            if (web != null) open(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(web))) else toast("No se pudo abrir")
        }
    }
    val raInstalled = BuiltInEmulators.retroarchPackages.any { pkg ->
        runCatching { context.packageManager.getPackageInfo(pkg, 0); true }.getOrDefault(false)
    }
    buildList {
        add(SettingItem.Info("Nada se instala solo", "Se abre Google Play o la web oficial y tú confirmas. Android pedirá permiso para instalar APKs la primera vez."))
        val systems = lib.systems.filter { it.kind == SystemKind.ROMS }
            .sortedByDescending { (lib.games[it.id]?.size ?: 0) > 0 }
        systems.forEach { sys ->
            val n = lib.games[sys.id]?.size ?: 0
            val emus = BuiltInEmulators.forSystem(sys, emptyList()).filter { it.core == null && !it.spec.chooser }
            if (emus.isEmpty()) return@forEach
            val anyInstalled = emus.any { app.launcher.isInstalled(it, s) }
            add(SettingItem.Header(sys.name + (if (n > 0) " · $n juegos" else "") + if (anyInstalled) " · ✓" else if (n > 0) " · falta emulador" else ""))
            emus.distinctBy { it.spec.packageName }.forEach { e ->
                val src = com.androemu.launcher.data.EmulatorSources.byId[e.id]
                val installed = app.launcher.isInstalled(e, s)
                add(SettingItem.Action(e.name, src?.note?.ifBlank { null } ?: (src?.web ?: src?.play?.let { "Google Play" }), detail = if (installed) "✓ instalado" else if (src?.play != null || src?.web != null) "Instalar" else "—") {
                    if (src != null) openSource(src) else toast("Sin enlace oficial conocido")
                })
            }
        }
        add(SettingItem.Header("Ajustes automáticos"))
        add(SettingItem.Action("PPSSPP: aplicar ajustes X5 Pro", "Vulkan, resolución 3x y sin controles táctiles. Se escriben solos en PSP/SYSTEM/ppsspp.ini (se guarda copia .bak). Cierra PPSSPP antes.") {
            runCatching { com.androemu.launcher.data.PpssppConfig.apply() }
                .onSuccess { toast("Listo: ${it.absolutePath}") }
                .onFailure { toast(it.message ?: "No se pudo escribir ppsspp.ini") }
        })
        add(SettingItem.Info("Dolphin (GameCube/Wii)", "Un paso: Dolphin › Configuración › Datos de usuario › Importar › dolphin-x5pro.zip (en el zip de Releases)."))
        add(SettingItem.Info("Los demás", "Funcionan bien con sus ajustes de fábrica. Android no deja a Andro-EMU escribir en Android/data de otras apps, así que Azahar, Eden, DuckStation, NetherSX2… se ajustan desde su propio menú si hace falta."))
        if (s.useRetroArch && s.retroarchSystems.isNotEmpty()) {
            val names = lib.systems.filter { it.id in s.retroarchSystems }.joinToString(", ") { it.shortName }
            add(SettingItem.Header("RetroArch (respaldo: $names)"))
            add(SettingItem.Action("RetroArch", com.androemu.launcher.data.EmulatorSources.retroarch.note, detail = if (raInstalled) "✓ instalado" else "Instalar") {
                openSource(com.androemu.launcher.data.EmulatorSources.retroarch)
            })
        }
        add(SettingItem.Action("Comprobar BIOS", "Algunas consolas necesitan BIOS de tu propia consola") { go("bios") })
    }
}

internal fun hotkeysPage(c: PageCtx): List<SettingItem> = with(c) {
    val hk = RaCatalog.buttonLabel(s.hotkeyButton)
    buildList {
        add(SettingItem.Toggle("Teclas rápidas de Andro-EMU", s.hotkeysEnabled,
            "Mantén el botón de hotkey y pulsa otro. Se aplican en RetroArch al lanzar desde Andro-EMU. Funcionan con el mando del Jugador 1.") { v -> set { it.copy(hotkeysEnabled = v) } })
        add(SettingItem.Choice("Botón base de las hotkeys", s.hotkeyButton, RaCatalog.buttons.filter { it.first in setOf("110", "109", "106", "107", "108") },
            "Home (PS / Guía) es lo más cómodo. Si tu mando principal no tiene Home, elige Select.") { v -> set { it.copy(hotkeyButton = v) } })
        RetroArchConfig.padWithoutHome()?.let { name ->
            if (s.hotkeyButton == "110") add(SettingItem.Action("⚠ \"$name\" no tiene botón Home", "Pulsa para usar Select como base") { set { it.copy(hotkeyButton = "109") } })
        }
        add(SettingItem.Header("$hk + …"))
        val used = s.hotkeyMap.values.groupingBy { it }.eachCount()
        RaCatalog.hotkeys.forEach { h ->
            val cur = s.hotkeyMap[h.action]
            val clash = cur != null && (used[cur] ?: 0) > 1
            add(SettingItem.Choice<String?>(
                h.label, cur,
                listOf<Pair<String?, String>>(null to "Nada") + RaCatalog.buttons.filter { it.first != s.hotkeyButton }.map { it.first to it.second },
                if (clash) "⚠ Ese botón ya se usa en otra tecla rápida" else null,
            ) { v -> set { it.copy(hotkeyMap = if (v == null) it.hotkeyMap - h.action else it.hotkeyMap + (h.action to v)) } })
        }
        add(SettingItem.Action("Restablecer combinaciones", "Base Home: + Start salir, + R1 guardar, + L1 cargar, + △ menú…") {
            set { it.copy(hotkeysEnabled = true, hotkeyMap = RaCatalog.defaultHotkeys) }
        })
        add(SettingItem.Info("Emuladores aparte", "Dolphin, NetherSX2, aPS3e, PPSSPP… tienen sus propias teclas rápidas: ver mandos/hotkeys.md en el paquete de configuraciones."))
    }
}

internal fun remapPage(c: PageCtx, player: Int): List<SettingItem> = with(c) {
    val binds = s.padRemap[player].orEmpty()
    fun upd(f: (Map<String, String>) -> Map<String, String>) = set { st ->
        val nb = f(st.padRemap[player].orEmpty())
        st.copy(padRemap = if (nb.isEmpty()) st.padRemap - player else st.padRemap + (player to nb))
    }
    buildList {
        add(SettingItem.Choice("Jugador", player, (1..RetroArchConfig.MAX_PLAYERS).map { it to "Jugador $it" + if (s.padRemap[it]?.isNotEmpty() == true) " ●" else "" }) { v ->
            nav.popBackStack(); go("remap:$v")
        })
        add(SettingItem.Info("Cómo funciona", "Para cada botón del juego elige qué botón de tu mando lo hace. \"Por defecto\" = lo que RetroArch detecta solo. Se aplica en todos los juegos de RetroArch lanzados desde Andro-EMU."))
        add(SettingItem.Action("Mapear pulsando botones", "Asistente: mantén un botón 4 s para elegir el mando y luego pulsa cada botón", Icons.Filled.Gamepad) {
            nav.navigate("remapWizard/$player")
        })
        add(SettingItem.Action("Estilo Nintendo (A a la derecha)", "Intercambia A↔B y X↔Y") { upd { it + RaCatalog.nintendoLayout } })
        add(SettingItem.Header("Botones"))
        RaCatalog.retroPad.forEach { (id, label) ->
            add(SettingItem.Choice<String?>(label, binds[id], listOf<Pair<String?, String>>(null to "Por defecto") + RaCatalog.buttons) { v ->
                upd { m -> if (v == null) m - id else m + (id to v) }
            })
        }
        val dup = binds.values.groupingBy { it }.eachCount().filter { it.value > 1 }.keys
        if (dup.isNotEmpty()) add(SettingItem.Info("⚠ Botones repetidos", dup.joinToString { RaCatalog.buttonLabel(it) }))
        add(SettingItem.Action("Restablecer Jugador $player") { upd { emptyMap() } })
        add(SettingItem.Info("Mandos aparte de RetroArch", "Dolphin, NetherSX2, PPSSPP… se remapean en su menú de Controles (ver el paquete de configuraciones)."))
    }
}
