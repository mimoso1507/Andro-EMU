package com.androemu.launcher.launch

import android.content.Context
import com.androemu.launcher.data.AppSettings
import com.androemu.launcher.data.BiosCatalog
import com.androemu.launcher.model.Game
import com.androemu.launcher.model.GameSystem
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Netplay de RetroArch en red local: la BOX es anfitrión y las laptops (Windows) y el celular se unen.
 * El auto-anfitrión usa la interfaz de comandos de red de RetroArch (UDP 55355, "NETPLAY_HOST_TOGGLE").
 */
object Netplay {

    const val CMD_PORT = 55355

    /** Core recomendado para Netplay por sistema: ligero, determinista y disponible en Android y Windows. */
    private val recommended = mapOf(
        "psx" to "pcsx_rearmed", "nes" to "fceumm", "snes" to "snes9x", "megadrive" to "genesis_plus_gx",
        "mastersystem" to "genesis_plus_gx", "n64" to "mupen64plus_next", "arcade" to "fbneo", "neogeo" to "fbneo",
        "gba" to "mgba", "gb" to "gambatte", "gbc" to "gambatte", "pcengine" to "mednafen_pce_fast",
    )

    fun coreFor(s: AppSettings, system: GameSystem): String? =
        s.netplayCores[system.id]?.takeIf { it in system.retroarchCores }
            ?: recommended[system.id]?.takeIf { it in system.retroarchCores }
            ?: system.retroarchCores.firstOrNull()

    /** Opciones de core necesarias para más de 2 jugadores. */
    fun coreOptionsFor(systemId: String, core: String, players: Int): Map<String, String> = when {
        players <= 2 -> emptyMap()
        systemId == "psx" -> com.androemu.launcher.data.RaCatalog.psxMultitapOptions(multitapFor(systemId, players)!!)
            .filterKeys { it.startsWith(corePrefix(core)) }
        else -> emptyMap() // el multitap de SNES es un tipo de mando del puerto 2 (ver multitapFor)
    }

    /** Multitap necesario para [players] jugadores, o null si no hace falta. */
    fun multitapFor(systemId: String, players: Int): com.androemu.launcher.data.Multitap? = when {
        players <= 2 -> null
        systemId == "psx" -> if (players > 5) com.androemu.launcher.data.Multitap.BOTH else com.androemu.launcher.data.Multitap.PORT1
        systemId == "snes" -> com.androemu.launcher.data.Multitap.PORT2
        else -> null
    }

    private fun corePrefix(core: String) = when (core) {
        "pcsx_rearmed" -> "pcsx_rearmed_"
        "swanstation" -> "swanstation_"
        "mednafen_psx_hw" -> "beetle_psx_hw_"
        "mednafen_psx" -> "beetle_psx_enable"
        else -> core
    }

    /** IPs v4 de la BOX en la red local (Ethernet y Wi-Fi). */
    fun localIps(): List<String> = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .sortedBy { if (it.name.startsWith("eth")) 0 else 1 }
            .flatMap { ni -> ni.inetAddresses.toList().filterIsInstance<Inet4Address>().map { it.hostAddress ?: "" } }
            .filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

    /** Líneas extra del .cfg generado para la partida de anfitrión. */
    fun hostCfg(s: AppSettings): Map<String, String> = buildMap {
        put("netplay_nickname", s.netplayNick.ifBlank { "BOX" })
        put("netplay_ip_port", "${s.netplayPort}")
        put("netplay_password", s.netplayPassword)
        put("netplay_public_announce", "false")
        put("netplay_use_mitm_server", "false")
        put("netplay_allow_pausing", "true")
        put("netplay_max_connections", "${(s.netplayPlayers - 1).coerceAtLeast(1)}")
        put("input_max_users", "${s.netplayPlayers}")
        put("network_cmd_enable", "true")
        put("network_cmd_port", "$CMD_PORT")
    }

    /** Envía NETPLAY_HOST_TOGGLE a RetroArch pasado el retardo, una sola vez (dos veces lo apagaría). */
    fun scheduleAutoHost(s: AppSettings) {
        if (!s.netplayAutoHost) return
        val delayMs = s.netplayHostDelaySec * 1000L
        Thread {
            runCatching {
                Thread.sleep(delayMs)
                DatagramSocket().use { sock ->
                    val data = "NETPLAY_HOST_TOGGLE".toByteArray()
                    sock.send(DatagramPacket(data, data.size, InetAddress.getByName("127.0.0.1"), CMD_PORT))
                }
            }
        }.apply { isDaemon = true; name = "netplay-autohost" }.start()
    }

    private fun retroarchVersion(context: Context, s: AppSettings): String? = runCatching {
        context.packageManager.getPackageInfo(s.retroarchPackage, 0).versionName
    }.getOrNull()

    private fun crlf(t: String) = t.replace("\r\n", "\n").trim('\n').replace("\n", "\r\n") + "\r\n"

    /** Para los .bat: quita la sangría de cada línea. */
    private fun batText(t: String) = crlf(t.lines().joinToString("\n") { it.trimStart() })

    private fun batFor(s: AppSettings, ip: String, core: String, romName: String, systemId: String, hasOpt: Boolean): String {
        val pw = if (s.netplayPassword.isNotBlank()) """>> "%CFG%" echo netplay_password = "${s.netplayPassword}"""" else "rem sin contraseña"
        val opt = if (hasOpt) """
            >> "%CFG%" echo global_core_options = "true"
            >> "%CFG%" echo core_options_path = "%~dp0opciones\$systemId.opt"
        """.trimIndent() else "rem sin opciones de core especiales"
        val tap = if (systemId == "snes" && multitapFor(systemId, s.netplayPlayers) != null)
            """>> "%CFG%" echo input_libretro_device_p2 = "${com.androemu.launcher.data.RaCatalog.SNES_MULTITAP_DEVICE}"""" else "rem sin multitap de SNES"
        return batText("""
            @echo off
            setlocal
            rem ===== Andro-EMU - Netplay: unirse a la partida de la BOX =====
            rem Edita estas lineas si hace falta:
            set "RA=C:\RetroArch-Win64\retroarch.exe"
            set "IP=$ip"
            set "PUERTO=${s.netplayPort}"
            set "CORE=${core}_libretro.dll"
            set "ROM=%~dp0roms\$romName"

            set "NICK="
            set /p "NICK=Tu nombre (Enter = %COMPUTERNAME%): "
            if "%NICK%"=="" set "NICK=%COMPUTERNAME%"
            if not exist "%RA%" (
              echo No encuentro RetroArch en "%RA%". Abre este archivo con el Bloc de notas y corrige la linea RA.
              pause
              exit /b 1
            )
            if not exist "%ROM%" (
              echo Falta el juego: "%ROM%". Copia el mismo archivo que tiene la BOX dentro de la carpeta roms.
              pause
              exit /b 1
            )
            for %%I in ("%RA%") do set "RADIR=%%~dpI"
            set "CFG=%TEMP%\androemu_netplay.cfg"
            > "%CFG%" echo input_max_users = "${s.netplayPlayers}"
            $pw
            $opt
            $tap
            echo Conectando con la BOX %IP%:%PUERTO% como %NICK% ...
            start "" "%RA%" -L "%RADIR%cores\%CORE%" "%ROM%" --connect %IP% --port %PUERTO% --nick "%NICK%" --appendconfig "%CFG%"
        """)
    }

    /**
     * Crea `<config>/netplay-kit/` y `netplay-kit.zip` con:
     * LEEME.txt, un .bat por juego (o uno genérico), opciones de core y la lista de BIOS necesarias.
     */
    fun writeKit(context: Context, s: AppSettings, system: GameSystem?, game: Game?): File {
        val dir = File(s.configDir, "netplay-kit").apply { deleteRecursively(); mkdirs() }
        File(dir, "roms").mkdirs()
        val ip = localIps().firstOrNull() ?: "192.168.1.X"
        val raVer = retroarchVersion(context, s)
        val core = system?.let { coreFor(s, it) }
        val players = s.netplayPlayers

        if (system != null && core != null) {
            val opts = coreOptionsFor(system.id, core, players)
            if (opts.isNotEmpty()) {
                File(dir, "opciones").mkdirs()
                File(dir, "opciones/${system.id}.opt").writeText(crlf(opts.entries.joinToString("\n") { "${it.key} = \"${it.value}\"" }))
            }
            val rom = game?.let { File(it.path).name } ?: "NOMBRE_DEL_JUEGO.ext"
            val title = game?.name?.replace(Regex("[\\\\/:*?\"<>|]"), "") ?: system.shortName
            File(dir, "Unirse - $title.bat").writeText(batFor(s, ip, core, rom, system.id, opts.isNotEmpty()))
        }

        val bios = system?.let { BiosCatalog.forSystem(it.id) }.orEmpty()
        val versionLine = raVer?.let { "La BOX tiene RetroArch $it. Instala EXACTAMENTE esa versión en todas las laptops y en el celular." }
            ?: "Instala la MISMA versión de RetroArch en la BOX, las laptops y el celular (mírala en RetroArch > Información)."
        val stable = raVer?.substringBefore(' ')?.substringBefore('_')
        val readme = buildString {
            appendLine("ANDRO-EMU · KIT DE NETPLAY (red local)")
            appendLine("=====================================")
            appendLine()
            appendLine("Anfitrión: la BOX  ·  IP: $ip  ·  Puerto: ${s.netplayPort}" + if (s.netplayPassword.isNotBlank()) "  ·  Contraseña: ${s.netplayPassword}" else "")
            if (system != null) appendLine("Sistema: ${system.name}  ·  Core: ${core ?: "-"}  ·  Jugadores: $players")
            if (game != null) appendLine("Juego: ${game.name}  (archivo: ${File(game.path).name})")
            appendLine()
            appendLine("1) MISMA VERSIÓN EN TODOS")
            appendLine("   $versionLine")
            appendLine("   Página oficial: https://www.retroarch.com/?page=platforms")
            if (stable != null) {
                appendLine("   Windows 64 bits, versión $stable: https://buildbot.libretro.com/stable/$stable/windows/x86_64/")
                appendLine("   Android, versión $stable:        https://buildbot.libretro.com/stable/$stable/android/")
            }
            appendLine("   Instala en Windows en C:\\RetroArch-Win64 (o edita la línea RA del .bat).")
            appendLine()
            appendLine("2) MISMO CORE")
            appendLine("   En cada RetroArch: Menú principal > Actualizador en línea > Descargador de cores > ${core ?: "(el del sistema)"}.")
            appendLine("   Descarga los cores el mismo día en todos los equipos para que coincidan.")
            appendLine()
            appendLine("3) MISMO JUEGO")
            appendLine("   Copia el MISMO archivo del juego que tiene la BOX en la carpeta 'roms' de este kit (no se incluye ningún juego).")
            appendLine("   Debe ser idéntico (mismo nombre y mismo contenido), si no RetroArch no deja unirse.")
            appendLine()
            if (bios.isNotEmpty()) {
                appendLine("4) BIOS (cópialas de tu propia consola a la carpeta 'system' de RetroArch)")
                bios.forEach { appendLine("   ${it.file.padEnd(18)} MD5 ${it.md5}  ${if (it.required) "(obligatoria)" else "(opcional)"}  ${it.note}") }
                appendLine()
            }
            appendLine("5) LAPTOPS CON WINDOWS 10")
            appendLine("   Doble clic en 'Unirse - ….bat'. Escribe tu nombre y listo.")
            appendLine("   Si Windows pregunta por el Firewall, permite RetroArch en redes PRIVADAS.")
            appendLine()
            appendLine("6) CELULAR (RetroArch Android)")
            appendLine("   Menú principal > Netplay > Refrescar lista de anfitriones de netplay (LAN) > elige la BOX.")
            appendLine("   Si no aparece: Netplay > Conectar a anfitrión de netplay > escribe $ip y puerto ${s.netplayPort}.")
            appendLine("   Si pide el juego, cárgalo (el mismo archivo) y vuelve a conectar.")
            appendLine()
            appendLine("7) EN LA BOX")
            appendLine("   En Andro-EMU: elige el juego > SELECT > Jugar en red (anfitrión).")
            appendLine("   Andro-EMU intenta activar el anfitrión solo a los ${s.netplayHostDelaySec} s. Si no se activa,")
            appendLine("   abre el menú de RetroArch > Netplay > Hospedar partida (o asigna la tecla rápida 'Netplay: anfitrión').")
            appendLine()
            appendLine("CONSEJOS")
            appendLine(" · Mejor la BOX por cable de red; laptops y celular en Wi-Fi de 5 GHz.")
            appendLine(" · Si hay tirones: RetroArch > Ajustes > Red > 'Frames de retraso de entrada' 1-2 en los que se unen.")
            appendLine(" · Más de 2 jugadores en PS1 (p. ej. Crash Team Racing) necesita multitap: el kit lo activa en el core.")
            appendLine(" · Wii (Mario Kart Wii) no funciona con Netplay de RetroArch: juega a pantalla partida en la BOX.")
        }
        File(dir, "LEEME.txt").writeText(crlf(readme))

        val zip = File(s.configDir, "netplay-kit.zip")
        ZipOutputStream(zip.outputStream()).use { zos ->
            dir.walkTopDown().forEach { f ->
                val rel = f.relativeTo(dir).path.replace('\\', '/')
                if (rel.isEmpty()) return@forEach
                if (f.isDirectory) { zos.putNextEntry(ZipEntry("netplay-kit/$rel/")); zos.closeEntry() }
                else { zos.putNextEntry(ZipEntry("netplay-kit/$rel")); f.inputStream().use { it.copyTo(zos) }; zos.closeEntry() }
            }
        }
        return zip
    }
}
