package com.androemu.launcher.data

import android.view.InputDevice
import com.androemu.launcher.model.Game
import com.androemu.launcher.model.GameSystem
import kotlinx.serialization.Serializable
import java.io.File

/**
 * Ajustes de RetroArch que Andro-EMU escribe en un .cfg generado al lanzar cada juego.
 * `null` o clave ausente = "Por defecto" (se hereda del perfil global o del retroarch.cfg del usuario).
 */
@Serializable
data class RaProfile(
    /** Claves de retroarch.cfg (ver [RaCatalog]). */
    val cfg: Map<String, String> = emptyMap(),
    /** Multiplicador de resolución interna 1..4 (1 = nativa). */
    val resolution: Int? = null,
    /** Puerto (1..4) -> id de dispositivo libretro (input_libretro_device_pN). */
    val devices: Map<Int, Int> = emptyMap(),
    /** Opciones del core (clave = valor) que se escriben en el .opt del sistema. */
    val coreOptions: Map<String, String> = emptyMap(),
    /** Multitap (PS1: puerto 1, 2 o ambos; SNES: puerto 2). null = Por defecto (desactivado). */
    val multitap: Multitap? = null,
) {
    val isEmpty: Boolean get() = cfg.isEmpty() && resolution == null && devices.isEmpty() && coreOptions.isEmpty() && multitap == null
}

enum class Multitap(val label: String) {
    OFF("Desactivado"), PORT1("Puerto 1"), PORT2("Puerto 2"), BOTH("Puertos 1 y 2")
}

enum class PlayerAssign(val label: String) {
    AUTO("Automático (orden de conexión)"), MANUAL("Manual (elijo qué mando es cada jugador)")
}

/** Un mando conectado tal como lo identifica RetroArch para las reservas: "vid:pid nombre". */
data class PadInfo(val descriptor: String, val name: String)

data class RaOption(
    val key: String,
    val label: String,
    val section: String,
    val options: List<Pair<String, String>>,
    val desc: String? = null,
)

object RaCatalog {
    private val YES_NO = listOf("true" to "Sí", "false" to "No")

    /** Proporciones principales. Índices de aspect_ratio_index de RetroArch 1.19+. */
    val aspects = listOf(
        "22" to "Proporcionada por el core",
        "0" to "4:3",
        "1" to "16:9",
        "2" to "16:10",
        "4" to "21:9",
        "15" to "8:7 (NES / SNES)",
        "7" to "3:2 (GBA)",
        "5" to "1:1",
        "21" to "Píxel cuadrado",
        "24" to "Estirar a pantalla completa",
    )

    private val combos = listOf(
        "0" to "Ninguno", "1" to "Abajo + Y + L1 + R1", "2" to "L3 + R3", "3" to "L1 + R1 + Start + Select",
        "4" to "Start + Select", "5" to "L3 + R1", "6" to "L1 + R1", "7" to "Mantener Start (2 s)",
        "8" to "Mantener Select (2 s)", "9" to "Abajo + Select", "10" to "L2 + R2",
    )

    val all: List<RaOption> = listOf(
        RaOption("aspect_ratio_index", "Proporción de pantalla", "Vídeo", aspects),
        RaOption("video_scale_integer", "Escalado entero", "Vídeo", YES_NO, "Píxeles nítidos sin deformar; deja bordes"),
        RaOption("video_smooth", "Suavizado bilineal", "Vídeo", YES_NO),
        RaOption("video_shader_enable", "Activar shaders", "Vídeo", YES_NO),
        RaOption("video_crop_overscan", "Recortar overscan", "Vídeo", YES_NO),
        RaOption("video_rotation", "Rotación", "Vídeo", listOf("0" to "Normal", "1" to "90°", "2" to "180°", "3" to "270°")),
        RaOption("video_vsync", "Sincronía vertical (VSync)", "Vídeo", YES_NO),
        RaOption("video_threaded", "Vídeo en hilo aparte", "Vídeo", YES_NO, "Más velocidad a cambio de algo de latencia"),
        RaOption("video_driver", "Driver de vídeo", "Vídeo", listOf("vulkan" to "Vulkan", "gl" to "OpenGL ES")),
        RaOption("fps_show", "Mostrar FPS", "Vídeo", YES_NO),
        RaOption("audio_enable", "Sonido", "Audio", YES_NO),
        RaOption("audio_latency", "Latencia de audio", "Audio", listOf("32" to "32 ms", "64" to "64 ms", "96" to "96 ms", "128" to "128 ms")),
        RaOption("audio_volume", "Volumen", "Audio", listOf("-12.0" to "-12 dB", "-6.0" to "-6 dB", "0.0" to "0 dB", "3.0" to "+3 dB", "6.0" to "+6 dB")),
        RaOption("run_ahead_enabled", "Run-ahead (reduce retraso)", "Latencia", YES_NO, "Consume CPU; ideal en 8 y 16 bits"),
        RaOption("run_ahead_frames", "Frames de run-ahead", "Latencia", (1..4).map { "$it" to "$it" }),
        RaOption("run_ahead_secondary_instance", "Run-ahead con segunda instancia", "Latencia", YES_NO),
        RaOption("savestate_auto_save", "Guardar estado al salir", "Partidas", YES_NO),
        RaOption("savestate_auto_load", "Cargar estado al entrar", "Partidas", YES_NO),
        RaOption("autosave_interval", "Autoguardado de SRAM", "Partidas", listOf("0" to "Desactivado", "10" to "Cada 10 s", "30" to "Cada 30 s", "60" to "Cada minuto")),
        RaOption("rewind_enable", "Rebobinado", "Partidas", YES_NO, "Consume memoria y CPU"),
        RaOption("rewind_granularity", "Precisión del rebobinado", "Partidas", listOf("1" to "Cada frame", "2" to "Cada 2", "4" to "Cada 4", "8" to "Cada 8")),
        RaOption("fastforward_ratio", "Límite de avance rápido", "Partidas", listOf("0.0" to "Sin límite", "2.0" to "x2", "3.0" to "x3", "4.0" to "x4")),
        RaOption("input_max_users", "Número máximo de jugadores", "Mandos", (1..8).map { "$it" to "$it" }),
        RaOption("input_player1_analog_dpad_mode", "Stick como cruceta (J1)", "Mandos",
            listOf("0" to "No", "1" to "Stick izquierdo", "2" to "Stick derecho", "3" to "Stick izq. forzado")),
        RaOption("input_menu_toggle_gamepad_combo", "Combo para abrir el menú", "Mandos", combos),
        RaOption("input_quit_gamepad_combo", "Combo para salir del juego", "Mandos", combos),
        RaOption("input_autodetect_enable", "Autoconfigurar mandos", "Mandos", YES_NO),
        RaOption("input_overlay_enable", "Controles táctiles en pantalla", "Mandos", YES_NO),
        RaOption("pause_nonactive", "Pausar al perder el foco", "Interfaz", YES_NO),
        RaOption("video_font_enable", "Mostrar notificaciones", "Interfaz", YES_NO),
        RaOption("menu_driver", "Estilo del menú de RetroArch", "Interfaz", listOf("ozone" to "Ozone", "xmb" to "XMB", "rgui" to "RGUI", "glui" to "Material UI")),
        RaOption("confirm_quit", "Confirmar al salir", "Interfaz", YES_NO),
        RaOption("cheevos_enable", "RetroAchievements", "Logros", YES_NO, "Usuario y contraseña se ponen en RetroArch"),
        RaOption("cheevos_hardcore_mode_enable", "Modo hardcore", "Logros", YES_NO),
    )

    val sections: List<String> get() = all.map { it.section }.distinct()

    /** Botones del mando en RetroArch para Android (son los keycodes de Android). */
    val buttons: List<Pair<String, String>> = listOf(
        "109" to "Select", "108" to "Start", "110" to "Home / PS / Guía",
        "96" to "A · ✕ (abajo)", "97" to "B · ○ (derecha)", "99" to "X · □ (izquierda)", "100" to "Y · △ (arriba)",
        "102" to "L1", "103" to "R1", "104" to "L2", "105" to "R2", "106" to "L3", "107" to "R3",
        "h0up" to "Cruceta arriba", "h0down" to "Cruceta abajo", "h0left" to "Cruceta izquierda", "h0right" to "Cruceta derecha",
    )

    fun buttonLabel(v: String?) = buttons.firstOrNull { it.first == v }?.second ?: (v ?: "Nada")

    /** Acciones de tecla rápida (input_<acción>_btn) con su combinación por defecto estilo Batocera. */
    data class Hotkey(val action: String, val label: String, val default: String?)

    val hotkeys: List<Hotkey> = listOf(
        Hotkey("exit_emulator", "Salir del juego", "108"),
        Hotkey("menu_toggle", "Menú de RetroArch", "100"),
        Hotkey("save_state", "Guardar partida (estado)", "103"),
        Hotkey("load_state", "Cargar partida (estado)", "102"),
        Hotkey("state_slot_increase", "Ranura siguiente", "h0right"),
        Hotkey("state_slot_decrease", "Ranura anterior", "h0left"),
        Hotkey("toggle_fast_forward", "Avance rápido (on/off)", "105"),
        Hotkey("rewind", "Rebobinar (mantener)", "104"),
        Hotkey("pause_toggle", "Pausa", "96"),
        Hotkey("reset", "Reiniciar juego", "97"),
        Hotkey("screenshot", "Captura de pantalla", "99"),
        Hotkey("disk_next", "Cambiar disco", "h0down"),
        Hotkey("netplay_host_toggle", "Netplay: hospedar / parar", "h0up"),
        Hotkey("fps_toggle", "Mostrar FPS", null),
        Hotkey("shader_toggle", "Shaders on/off", null),
        Hotkey("audio_mute", "Silenciar", null),
        Hotkey("toggle_slowmotion", "Cámara lenta", null),
        Hotkey("runahead_toggle", "Run-ahead on/off", null),
    )

    /** Botones del RetroPad que se pueden remapear (input_playerN_<id>_btn). */
    val retroPad: List<Pair<String, String>> = listOf(
        "b" to "B (abajo)", "a" to "A (derecha)", "y" to "Y (izquierda)", "x" to "X (arriba)",
        "l" to "L1", "r" to "R1", "l2" to "L2", "r2" to "R2", "l3" to "L3", "r3" to "R3",
        "start" to "Start", "select" to "Select",
        "up" to "Arriba", "down" to "Abajo", "left" to "Izquierda", "right" to "Derecha",
    )

    /** Intercambio estilo Nintendo: el botón de la derecha confirma. */
    val nintendoLayout: Map<String, String> = mapOf("a" to "96", "b" to "97", "x" to "99", "y" to "100")

    val defaultHotkeys: Map<String, String> = hotkeys.mapNotNull { h -> h.default?.let { h.action to it } }.toMap()

    /** Tipos de mando por core (input_libretro_device_pN). */
    data class Device(val id: Int, val label: String)

    private val dolphinWii = listOf(
        Device(1, "Wiimote vertical"), Device(513, "Wiimote horizontal"), Device(769, "Wiimote + Nunchuk"),
        Device(1025, "Wiimote + Classic Controller"), Device(1281, "Wiimote + Classic Controller Pro"),
        Device(1793, "Wiimote + MotionPlus"), Device(2049, "Wiimote + MotionPlus horizontal"),
        Device(2305, "Wiimote + MotionPlus + Nunchuk"), Device(1536, "Wiimote real (DolphinBar)"),
        Device(1537, "Mando de GameCube"),
    )
    private val retroPadDevices = listOf(Device(1, "Mando (RetroPad)"), Device(5, "Mando analógico"))

    fun devicesFor(systemId: String, core: String?): List<Device> = when {
        core == "dolphin" && systemId == "wii" -> dolphinWii
        core == "dolphin" -> listOf(Device(1, "Mando de GameCube"))
        else -> retroPadDevices
    }

    /** Opciones de core que aplican el multiplicador de resolución. Vacío si el core no lo admite. */
    fun resolutionOptions(core: String?, mult: Int): Map<String, String> {
        val m = mult.coerceIn(1, 4)
        val vga = listOf("640x480", "1280x960", "1920x1440", "2560x1920")
        return when (core) {
            "dolphin" -> mapOf("dolphin_efb_scale" to "$m")
            "mupen64plus_next" -> mapOf("mupen64plus-EnableNativeResFactor" to "$m")
            "flycast" -> mapOf("reicast_internal_resolution" to vga[m - 1])
            "ppsspp" -> mapOf("ppsspp_internal_resolution" to listOf("480x272", "960x544", "1440x816", "1920x1088")[m - 1])
            "mednafen_psx_hw" -> mapOf("beetle_psx_hw_internal_resolution" to listOf("1x(native)", "2x", "2x", "4x")[m - 1])
            "swanstation" -> mapOf("swanstation_GPU_ResolutionScale" to "$m")
            "pcsx_rearmed" -> mapOf("pcsx_rearmed_neon_enhancement_enable" to if (m > 1) "enabled" else "disabled")
            else -> emptyMap()
        }
    }

    /** Sistemas con multitap configurable desde Andro-EMU y los puertos que admiten. */
    fun multitapChoices(systemId: String): List<Multitap> = when (systemId) {
        "psx" -> Multitap.entries
        "snes" -> listOf(Multitap.OFF, Multitap.PORT2)
        else -> emptyList()
    }

    /** Jugadores que permite el multitap elegido (para input_max_users). */
    fun multitapPlayers(systemId: String, m: Multitap?): Int? = when {
        m == null || m == Multitap.OFF -> null
        systemId == "psx" -> if (m == Multitap.BOTH) 8 else 5
        systemId == "snes" -> 5
        else -> null
    }

    /**
     * Opciones de core del multitap de PS1 para los tres cores (se escriben todas: el .opt es por sistema
     * y cada core solo lee las suyas).
     */
    fun psxMultitapOptions(m: Multitap): Map<String, String> {
        val p1 = m == Multitap.PORT1 || m == Multitap.BOTH
        val p2 = m == Multitap.PORT2 || m == Multitap.BOTH
        fun ed(b: Boolean) = if (b) "enabled" else "disabled"
        return mapOf(
            "pcsx_rearmed_multitap" to when (m) {
                Multitap.OFF -> "disabled"; Multitap.PORT1 -> "port 1"; Multitap.PORT2 -> "port 2"; Multitap.BOTH -> "ports 1 and 2"
            },
            "swanstation_Controller_MultitapMode" to when (m) {
                Multitap.OFF -> "Disabled"; Multitap.PORT1 -> "Port1Only"; Multitap.PORT2 -> "Port2Only"; Multitap.BOTH -> "BothPorts"
            },
            "beetle_psx_hw_enable_multitap_port1" to ed(p1), "beetle_psx_hw_enable_multitap_port2" to ed(p2),
            "beetle_psx_enable_multitap_port1" to ed(p1), "beetle_psx_enable_multitap_port2" to ed(p2),
        )
    }

    /** Tipo de mando "Super Multitap" de Snes9x / bsnes (RETRO_DEVICE_SUBCLASS(JOYPAD, 0)). */
    const val SNES_MULTITAP_DEVICE = 257

    fun supportsResolution(cores: List<String>): Boolean = cores.any { resolutionOptions(it, 2).isNotEmpty() }

    fun label(key: String, value: String?): String {
        if (value == null) return "Por defecto"
        return all.firstOrNull { it.key == key }?.options?.firstOrNull { it.first == value }?.second ?: value
    }
}

object RetroArchConfig {

    /** Jugadores que se pueden asignar y remapear (RetroArch admite hasta 8 en input_max_users). */
    const val MAX_PLAYERS = 8

    fun defaultBase(pkg: String) = "/storage/emulated/0/Android/data/$pkg/files/retroarch.cfg"

    /** Perfil efectivo: lo del sistema manda sobre lo global. */
    fun effective(s: AppSettings, systemId: String): RaProfile {
        val g = s.raGlobal
        val sys = s.raSystems[systemId] ?: RaProfile()
        return RaProfile(
            cfg = g.cfg + sys.cfg,
            resolution = sys.resolution ?: g.resolution,
            devices = g.devices + sys.devices,
            coreOptions = g.coreOptions + sys.coreOptions,
            multitap = sys.multitap ?: g.multitap,
        )
    }

    /** Nombre del primer mando conectado que no tiene botón Home/PS/Guía, o null. */
    fun padWithoutHome(): String? = InputDevice.getDeviceIds().toList().mapNotNull { InputDevice.getDevice(it) }
        .filter { d -> !d.isVirtual && (d.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD) }
        .firstOrNull { d -> !d.hasKeys(android.view.KeyEvent.KEYCODE_BUTTON_MODE)[0] }?.name

    /** Mandos de juego conectados, en el formato de reserva de RetroArch. */
    fun connectedPads(): List<PadInfo> = InputDevice.getDeviceIds().toList().mapNotNull { id ->
        val d = InputDevice.getDevice(id) ?: return@mapNotNull null
        val isPad = d.sources and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            d.sources and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if (!isPad || d.isVirtual) null
        else PadInfo("%04x:%04x %s".format(d.vendorId, d.productId, d.name), d.name)
    }.distinctBy { it.descriptor }

    private fun q(v: String) = "\"" + v.replace("\"", "") + "\""

    /**
     * Escribe `<config>/retroarch/<sistema>.cfg` con `#include` del retroarch.cfg del usuario más
     * los ajustes de Andro-EMU, y devuelve su ruta para pasarla en CONFIGFILE.
     * [extra] permite añadir líneas (p. ej. Netplay).
     */
    fun write(s: AppSettings, system: GameSystem, game: Game, core: String?, pkg: String, extra: Map<String, String> = emptyMap()): File {
        val dir = File(s.configDir, "retroarch").apply { mkdirs() }
        val prof = effective(s, system.id)
        val base = s.raBaseConfig.replace("%RAPKG%", pkg).ifBlank { defaultBase(pkg) }
        val lines = LinkedHashMap<String, String>()
        lines["config_save_on_exit"] = "false"
        lines.putAll(prof.cfg)
        prof.devices.forEach { (port, dev) -> lines["input_libretro_device_p$port"] = "$dev" }
        // Multitap: sube el número de jugadores si no se eligió otro y activa el adaptador.
        RaCatalog.multitapPlayers(system.id, prof.multitap)?.let { n ->
            if ("input_max_users" !in prof.cfg) lines["input_max_users"] = "$n"
        }
        if (system.id == "snes" && prof.multitap == Multitap.PORT2) lines["input_libretro_device_p2"] = "${RaCatalog.SNES_MULTITAP_DEVICE}"
        if (s.playerAssign == PlayerAssign.MANUAL) {
            (1..MAX_PLAYERS).forEach { p ->
                val d = s.playerDevices[p]
                if (!d.isNullOrBlank()) {
                    lines["input_player${p}_device_reservation_type"] = "1"
                    lines["input_player${p}_reserved_device"] = d
                }
            }
        }
        s.padRemap.forEach { (player, binds) ->
            binds.forEach { (btn, phys) -> lines["input_player${player}_${btn}_btn"] = phys }
        }
        if (s.hotkeysEnabled) {
            lines["input_enable_hotkey_btn"] = s.hotkeyButton
            RaCatalog.hotkeys.forEach { h ->
                val b = s.hotkeyMap[h.action]
                // "nul" deja la acción sin botón para que no choque con otra.
                lines["input_${h.action}_btn"] = b ?: "nul"
            }
            // Que el botón de hotkey no haga nada en el juego mientras se mantiene (evita pulsar Select sin querer).
            lines["input_hotkey_block_delay"] = "5"
        }
        val coreOpts = LinkedHashMap<String, String>()
        prof.resolution?.let { coreOpts.putAll(RaCatalog.resolutionOptions(core, it)) }
        if (system.id == "psx" && prof.multitap != null) coreOpts.putAll(RaCatalog.psxMultitapOptions(prof.multitap))
        coreOpts.putAll(prof.coreOptions)
        if (coreOpts.isNotEmpty()) {
            val opt = File(dir, "opciones/${system.id}.opt")
            opt.parentFile?.mkdirs()
            val existing = LinkedHashMap<String, String>()
            if (opt.isFile) opt.readLines().forEach { l ->
                val k = l.substringBefore('=').trim()
                if (k.isNotEmpty() && '=' in l) existing[k] = l.substringAfter('=').trim().trim('"')
            }
            existing.putAll(coreOpts)
            opt.writeText(existing.entries.joinToString("\n", postfix = "\n") { (k, v) -> "$k = ${q(v)}" })
            lines["global_core_options"] = "true"
            lines["core_options_path"] = opt.absolutePath
        }
        lines.putAll(extra)
        val out = File(dir, "${system.id}.cfg")
        val text = buildString {
            appendLine("# Generado por Andro-EMU para ${system.name} · ${game.name}. Se reescribe en cada lanzamiento.")
            appendLine("#include ${q(base)}")
            lines.forEach { (k, v) -> appendLine("$k = ${q(v)}") }
        }
        out.writeText(text)
        return out
    }
}
