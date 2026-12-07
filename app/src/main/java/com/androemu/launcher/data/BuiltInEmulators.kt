package com.androemu.launcher.data

import com.androemu.launcher.model.EmulatorDef
import com.androemu.launcher.model.GameSystem
import com.androemu.launcher.model.LaunchAction
import com.androemu.launcher.model.LaunchSpec

/**
 * Emuladores conocidos. Los paquetes y actividades pueden cambiar entre versiones de cada
 * emulador: si alguno deja de funcionar se puede redefinir en `custom_emulators.json`
 * dentro de la carpeta de configuración (ver README).
 */
object BuiltInEmulators {

    const val RETROARCH_ACTIVITY = "com.retroarch.browser.retroactivity.RetroActivityFuture"
    const val CHOOSER_ID = "android_chooser"

    val retroarchPackages = listOf("com.retroarch.aarch64", "com.retroarch", "com.retroarch.ra32")

    fun retroarch(core: String, systems: List<String>) = EmulatorDef(
        id = "retroarch:$core",
        name = "RetroArch · $core",
        systems = systems,
        core = core,
        spec = LaunchSpec(
            packageName = "%RAPKG%",
            activity = RETROARCH_ACTIVITY,
            action = LaunchAction.MAIN,
            categories = listOf("android.intent.category.LAUNCHER"),
            extras = mapOf(
                "ROM" to "%ROM%",
                "LIBRETRO" to "/data/data/%RAPKG%/cores/%CORE%_libretro_android.so",
                "CONFIGFILE" to "/storage/emulated/0/Android/data/%RAPKG%/files/retroarch.cfg",
                "QUITFOCUS" to "",
            ),
            grantUri = false,
        ),
    )

    // Paquetes, actividades y extras contrastados con las reglas públicas de lanzamiento para Android de ES-DE (2026).
    private const val LEANBACK = "android.intent.category.LEANBACK_LAUNCHER"
    private const val DEFAULT_CAT = "android.intent.category.DEFAULT"
    private const val IMAGINE = "com.imagine.BaseActivity"

    val standalone: List<EmulatorDef> = listOf(
        EmulatorDef(
            "ppsspp", "PPSSPP", listOf("psp"),
            LaunchSpec("org.ppsspp.ppsspp", "org.ppsspp.ppsspp.PpssppActivity", LaunchAction.VIEW, data = "%ROMSAF%", categories = listOf(DEFAULT_CAT)),
            altPackages = listOf("org.ppsspp.ppssppgold"),
        ),
        EmulatorDef(
            "ppsspp_gold", "PPSSPP Gold", listOf("psp"),
            LaunchSpec("org.ppsspp.ppssppgold", "org.ppsspp.ppsspp.PpssppActivity", LaunchAction.VIEW, data = "%ROMSAF%", categories = listOf(DEFAULT_CAT)),
        ),
        EmulatorDef(
            "duckstation", "DuckStation", listOf("psx"),
            LaunchSpec(
                "com.github.stenzek.duckstation", "com.github.stenzek.duckstation.EmulationActivity", LaunchAction.MAIN,
                extras = mapOf("bootPath" to "%ROMSAF%"), boolExtras = mapOf("resumeState" to false),
            ),
        ),
        EmulatorDef(
            "nethersx2", "NetherSX2 / AetherSX2", listOf("ps2"),
            LaunchSpec("xyz.aethersx2.android", "xyz.aethersx2.android.EmulationActivity", LaunchAction.MAIN, extras = mapOf("bootPath" to "%ROMTREE%")),
        ),
        EmulatorDef(
            "dolphin", "Dolphin", listOf("gc", "wii"),
            LaunchSpec(
                "org.dolphinemu.dolphinemu", "org.dolphinemu.dolphinemu.ui.main.TvMainActivity", LaunchAction.MAIN,
                extras = mapOf("AutoStartFile" to "%ROMSAF%"), categories = listOf(LEANBACK),
            ),
        ),
        EmulatorDef(
            "dolphin_mmjr", "Dolphin MMJR2", listOf("gc", "wii"),
            LaunchSpec("org.dolphinemu.mmjr", "org.dolphinemu.dolphinemu.ui.main.MainActivity", LaunchAction.VIEW, extras = mapOf("AutoStartFile" to "%ROMSAF%")),
        ),
        EmulatorDef(
            "azahar", "Azahar", listOf("n3ds"),
            LaunchSpec("org.azahar_emu.azahar", "org.citra.citra_emu.activities.EmulationActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
            altPackages = listOf("io.github.lime3ds.android"),
        ),
        EmulatorDef(
            "citra", "Citra", listOf("n3ds"),
            LaunchSpec("org.citra.citra_emu", "org.citra.citra_emu.activities.EmulationActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
            // Citra oficial (descontinuado), Canary/Nightly y bifurcaciones que conservan sus clases.
            altPackages = listOf("org.citra.citra_emu.canary", "org.citra.citra_emu.nightly", "org.gamerytb.citra", "io.github.borked3ds.android", "org.pablo.citra"),
        ),
        EmulatorDef(
            "citra_mmj", "Citra MMJ", listOf("n3ds"),
            LaunchSpec("org.citra.emu", "org.citra.emu.ui.EmulationActivity", LaunchAction.MAIN, extras = mapOf("GamePath" to "%ROM%")),
            altPackages = listOf("com.antutu.ABenchMark", "org.citra.emu.mmj"),
        ),
        EmulatorDef(
            "eden", "Eden", listOf("switch"),
            LaunchSpec("dev.eden.eden_emulator", "org.yuzu.yuzu_emu.activities.EmulationActivity", LaunchAction.NFC_TECH, data = "%ROMURI%"),
            altPackages = listOf("dev.legacy.eden_emulator", "com.miHoYo.Yuanshen", "dev.eden.eden_emulator.nightly", "dev.legacy.eden_emulator.nightly", "com.miHoYo.Yuanshen.nightly"),
        ),
        EmulatorDef(
            "switch_generic", "Emulador de Switch (Abrir con…)", listOf("switch"),
            LaunchSpec("", action = LaunchAction.VIEW, data = "%ROMURI%", chooser = true),
        ),
        // Fractal (fork de Cemu para Android): el que va fluido en la X5 Pro. Abre con VIEW + content://.
        EmulatorDef(
            "fractal", "Fractal", listOf("wiiu"),
            LaunchSpec("dev.dfd.fractal", "dev.dfd.fractal.emulation.EmulationActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
            altPackages = listOf("dev.dfd.fractal.teste", "dev.dfd.fractal.debug"),
        ),
        EmulatorDef(
            "cemu", "Cemu", listOf("wiiu"),
            LaunchSpec("info.cemu.cemu", "info.cemu.cemu.emulation.EmulationActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
        ),
        EmulatorDef(
            "aps3e_dir", "aPS3e (juego en carpeta)", listOf("ps3"),
            LaunchSpec("aenu.aps3e", "aenu.aps3e.EmulatorActivity", LaunchAction.APS3E, extras = mapOf("game_dir" to "%ROM%"), grantUri = false),
            altPackages = listOf("aenu.aps3e.premium"), onlyExtensions = listOf("ps3", ""),
        ),
        EmulatorDef(
            "aps3e_iso", "aPS3e (ISO)", listOf("ps3"),
            LaunchSpec("aenu.aps3e", "aenu.aps3e.EmulatorActivity", LaunchAction.APS3E, extras = mapOf("iso_uri" to "%ROMSAF%")),
            altPackages = listOf("aenu.aps3e.premium"), onlyExtensions = listOf("iso"),
        ),
        EmulatorDef(
            "winlator", "Winlator Cmod", listOf("windows"),
            LaunchSpec("com.winlator.cmod", "com.winlator.cmod.XServerDisplayActivity", LaunchAction.MAIN, extras = mapOf("shortcut_path" to "%ROM%"), grantUri = false),
            altPackages = listOf("com.winlator.vanilla"),
            notes = "El \"ROM\" es el acceso directo .desktop que crea Winlator para cada juego.",
        ),
        EmulatorDef(
            "redream", "Redream", listOf("dreamcast"),
            LaunchSpec("io.recompiled.redream", "io.recompiled.redream.MainActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
        ),
        EmulatorDef(
            "flycast", "Flycast", listOf("dreamcast", "arcade"),
            LaunchSpec("com.flycast.emulator", "com.flycast.emulator.MainActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
        ),
        EmulatorDef(
            "drastic", "DraStic", listOf("nds"),
            LaunchSpec("com.dsemu.drastic", "com.dsemu.drastic.DraSticActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
        ),
        EmulatorDef(
            "melonds", "melonDS", listOf("nds"),
            LaunchSpec("me.magnum.melonds", "me.magnum.melonds.ui.emulator.EmulatorActivity", LaunchAction.MELONDS, extras = mapOf("uri" to "%ROMSAF%")),
        ),
        EmulatorDef(
            "m64plusfz", "M64Plus FZ", listOf("n64"),
            LaunchSpec("org.mupen64plusae.v3.fzurita", "paulscode.android.mupen64plusae.SplashActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
            altPackages = listOf("org.mupen64plusae.v3.fzurita.pro", "org.mupen64plusae.v3.fzurita.amazon"),
        ),
        EmulatorDef(
            "yabasanshiro_sa", "Yaba Sanshiro 2", listOf("saturn"),
            LaunchSpec(
                "org.devmiyax.yabasanshioro2", "org.uoyabause.android.Yabause", LaunchAction.VIEW,
                extras = mapOf("org.uoyabause.android.FileNameUri" to "%ROMSAF%"),
            ),
            altPackages = listOf("org.devmiyax.yabasanshioro2.pro"),
        ),
        EmulatorDef(
            "mame4droid", "MAME4droid 2024", listOf("arcade", "neogeo"),
            LaunchSpec("com.seleuco.mame4d2024", "com.seleuco.mame4droid.MAME4droid", LaunchAction.VIEW, data = "%ROMURI%"),
        ),
        // ---- Emuladores sueltos para consolas clásicas (reglas de ES-DE para Android) ----
        EmulatorDef(
            "nes_emu", "NES.emu", listOf("nes"),
            LaunchSpec("com.explusalpha.NesEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMURI%", clearTask = false),
        ),
        EmulatorDef(
            "ines", "iNES", listOf("nes"),
            LaunchSpec("com.fms.ines.free", "com.fms.emulib.TVActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
            altPackages = listOf("com.fms.ines"),
        ),
        EmulatorDef(
            "nesoid", "Nesoid", listOf("nes"),
            LaunchSpec("com.androidemu.nes", "com.androidemu.nes.EmulatorActivity", LaunchAction.VIEW, data = "%ROM%", clearTask = false),
        ),
        EmulatorDef(
            "snes9x_explus", "Snes9x EX+", listOf("snes"),
            LaunchSpec("com.explusalpha.Snes9xPlus", IMAGINE, LaunchAction.VIEW, data = "%ROMSAF%", clearTask = false),
        ),
        EmulatorDef(
            "gbc_emu", "GBC.emu", listOf("gb", "gbc"),
            LaunchSpec("com.explusalpha.GbcEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMURI%", clearTask = false),
        ),
        EmulatorDef(
            "pizzaboy_gbc", "Pizza Boy GBC", listOf("gb", "gbc"),
            LaunchSpec("it.dbtecno.pizzaboypro", "it.dbtecno.pizzaboypro.MainActivity", LaunchAction.MAIN, extras = mapOf("rom_uri" to "%ROMSAF%")),
        ),
        EmulatorDef(
            "gba_emu", "GBA.emu", listOf("gba"),
            LaunchSpec("com.explusalpha.GbaEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMURI%", clearTask = false),
        ),
        EmulatorDef(
            "pizzaboy_gba", "Pizza Boy GBA", listOf("gba"),
            LaunchSpec("it.dbtecno.pizzaboygbapro", "it.dbtecno.pizzaboygbapro.MainActivity", LaunchAction.MAIN, extras = mapOf("rom_uri" to "%ROMSAF%")),
        ),
        EmulatorDef(
            "md_emu", "MD.emu", listOf("megadrive", "mastersystem"),
            LaunchSpec("com.explusalpha.MdEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMURI%", clearTask = false),
        ),
        EmulatorDef(
            "md_emu_cd", "MD.emu (CD)", listOf("segacd"),
            LaunchSpec("com.explusalpha.MdEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMSAF%", clearTask = false),
        ),
        EmulatorDef(
            "pizzaboy_sc", "Pizza Boy SC", listOf("megadrive", "mastersystem", "gamegear", "segacd"),
            LaunchSpec("it.dbtecno.pizzaboyscpro", "it.dbtecno.pizzaboyscpro.MainActivity", LaunchAction.MAIN, extras = mapOf("rom_uri" to "%ROMSAF%")),
        ),
        EmulatorDef(
            "saturn_emu", "Saturn.emu", listOf("saturn"),
            LaunchSpec("com.explusalpha.SaturnEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMSAF%", clearTask = false),
        ),
        EmulatorDef(
            "pce_emu", "PCE.emu", listOf("pcengine"),
            LaunchSpec("com.PceEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMURI%", clearTask = false),
            onlyExtensions = listOf("pce", "sgx", "zip", "7z"),
        ),
        EmulatorDef(
            "pce_emu_cd", "PCE.emu (CD)", listOf("pcengine"),
            LaunchSpec("com.PceEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMSAF%", clearTask = false),
            onlyExtensions = listOf("cue", "chd", "ccd"),
        ),
        EmulatorDef(
            "neo_emu", "NEO.emu", listOf("neogeo", "arcade"),
            LaunchSpec("com.explusalpha.NeoEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMSAF%", clearTask = false),
        ),
        EmulatorDef(
            "ngp_emu", "NGP.emu", listOf("ngp"),
            LaunchSpec("com.explusalpha.NgpEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMURI%", clearTask = false),
        ),
        EmulatorDef(
            "lynx_emu", "Lynx.emu", listOf("lynx"),
            LaunchSpec("com.explusalpha.LynxEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMURI%", clearTask = false),
        ),
        EmulatorDef(
            "swan_emu", "Swan.emu", listOf("wonderswan"),
            LaunchSpec("com.explusalpha.SwanEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMURI%", clearTask = false),
        ),
        EmulatorDef(
            "msx_emu", "MSX.emu", listOf("msx"),
            LaunchSpec("com.explusalpha.MsxEmu", IMAGINE, LaunchAction.VIEW, data = "%ROMSAF%", clearTask = false),
        ),
        EmulatorDef(
            "c64_emu", "C64.emu", listOf("c64"),
            LaunchSpec("com.explusalpha.C64Emu", IMAGINE, LaunchAction.VIEW, data = "%ROMSAF%", clearTask = false),
        ),
        EmulatorDef(
            CHOOSER_ID, "Abrir con… (elegir app)", emptyList(),
            LaunchSpec("", action = LaunchAction.VIEW, data = "%ROMURI%", chooser = true),
            notes = "Muestra el selector de Android con todas las apps que pueden abrir el archivo.",
        ),
    )

    /**
     * Emuladores aplicables a un sistema, en orden de prioridad: propios, sueltos (los que declara el
     * sistema y luego cualquier otro que lo soporte), núcleos de RetroArch (si [useRetroArch]) y "Abrir con…".
     */
    fun forSystem(system: GameSystem, custom: List<EmulatorDef>, useRetroArch: Boolean = true): List<EmulatorDef> {
        val list = mutableListOf<EmulatorDef>()
        custom.filter { it.systems.isEmpty() || system.id in it.systems }.let(list::addAll)
        system.standaloneEmulators.mapNotNull { id -> standalone.firstOrNull { it.id == id } }.let(list::addAll)
        standalone.filter { system.id in it.systems }.let(list::addAll)
        if (useRetroArch) system.retroarchCores.forEach { list += retroarch(it, listOf(system.id)) }
        standalone.filter { it.systems.isEmpty() }.let(list::addAll)
        return list.distinctBy { it.id }
    }
}
