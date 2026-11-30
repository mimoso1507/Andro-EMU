package com.androemu.launcher.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import com.androemu.launcher.data.BuiltInEmulators
import com.androemu.launcher.data.PlayerAssign
import com.androemu.launcher.data.RaCatalog
import com.androemu.launcher.data.RaProfile
import com.androemu.launcher.data.RetroArchConfig
import com.androemu.launcher.model.GameSystem
import com.androemu.launcher.model.SystemKind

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
        RaCatalog.all.filter { it.section == section }.forEach { opt ->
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
        add(SettingItem.Action("Ajustes por consola", "Lo de cada consola manda sobre esto", Icons.Filled.Tune) { go("consoles") })
        add(SettingItem.Action("Jugadores y mandos", s.playerAssign.label, Icons.Filled.Gamepad) { go("players") })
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
        val options = BuiltInEmulators.forSystem(sys, lib.customEmulators)
        add(SettingItem.Header("Emulador"))
        val labels = listOf<Pair<String?, String>>(null to "Automático") + options.map { e ->
            e.id to (e.name + if (app.launcher.isInstalled(e, s)) " ✓" else "")
        }
        add(SettingItem.Choice(sys.name, s.systemEmulator[sys.id], labels, "✓ = instalado") { v ->
            set { it.copy(systemEmulator = if (v == null) it.systemEmulator - sys.id else it.systemEmulator + (sys.id to v)) }
        })
        val chosen = s.systemEmulator[sys.id]?.let { cid -> options.firstOrNull { it.id == cid } }
        if (sys.retroarchCores.isEmpty()) {
            add(SettingItem.Info("Sin core de RetroArch", "Este sistema usa un emulador aparte: se configura dentro del emulador (ver el paquete de configuraciones)."))
            return@buildList
        }
        if (chosen != null && chosen.core == null) {
            add(SettingItem.Info("Emulador aparte elegido", "Estos ajustes solo se aplican al lanzar con RetroArch."))
        }
        val core = chosen?.core ?: sys.retroarchCores.first()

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
            (1..4).forEach { p ->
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
