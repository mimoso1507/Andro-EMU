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

    val standalone: List<EmulatorDef> = listOf(
        EmulatorDef(
            "ppsspp", "PPSSPP", listOf("psp"),
            LaunchSpec("org.ppsspp.ppsspp", "org.ppsspp.ppsspp.PpssppActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
        ),
        EmulatorDef(
            "ppsspp_gold", "PPSSPP Gold", listOf("psp"),
            LaunchSpec("org.ppsspp.ppssppgold", "org.ppsspp.ppsspp.PpssppActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
        ),
        EmulatorDef(
            "duckstation", "DuckStation", listOf("psx"),
            LaunchSpec(
                "com.github.stenzek.duckstation", "com.github.stenzek.duckstation.EmulationActivity",
                LaunchAction.MAIN, extras = mapOf("bootPath" to "%ROMSAF%"),
            ),
        ),
        EmulatorDef(
            "nethersx2", "NetherSX2", listOf("ps2"),
            LaunchSpec(
                "xyz.aethersx2.android", "xyz.aethersx2.android.EmulationActivity",
                LaunchAction.MAIN, extras = mapOf("bootPath" to "%ROMSAF%"),
            ),
        ),
        EmulatorDef(
            "aethersx2", "AetherSX2", listOf("ps2"),
            LaunchSpec(
                "xyz.aethersx2.android", "xyz.aethersx2.android.EmulationActivity",
                LaunchAction.MAIN, extras = mapOf("bootPath" to "%ROM%"),
            ),
        ),
        EmulatorDef(
            "dolphin", "Dolphin", listOf("gc", "wii"),
            LaunchSpec(
                "org.dolphinemu.dolphinemu", "org.dolphinemu.dolphinemu.ui.main.MainActivity",
                LaunchAction.MAIN, extras = mapOf("AutoStartFile" to "%ROMSAF%"),
            ),
        ),
        EmulatorDef(
            "dolphin_mmjr", "Dolphin MMJR2", listOf("gc", "wii"),
            LaunchSpec(
                "org.dolphinemu.mmjr", "org.dolphinemu.dolphinemu.ui.main.MainActivity",
                LaunchAction.MAIN, extras = mapOf("AutoStartFile" to "%ROM%"),
            ),
        ),
        EmulatorDef(
            "azahar", "Azahar", listOf("n3ds"),
            LaunchSpec(
                "io.github.lime3ds.android", "org.citra.citra_emu.activities.EmulationActivity",
                LaunchAction.MAIN, extras = mapOf("SelectedGame" to "%ROMSAF%"),
            ),
            altPackages = listOf("org.azahar_emu.azahar"),
        ),
        EmulatorDef(
            "citra_mmj", "Citra MMJ", listOf("n3ds"),
            LaunchSpec(
                "org.citra.emu", "org.citra.emu.ui.EmulationActivity",
                LaunchAction.MAIN, extras = mapOf("GamePath" to "%ROM%"),
            ),
        ),
        EmulatorDef(
            "eden", "Eden", listOf("switch"),
            LaunchSpec("dev.eden.eden_emulator", "org.yuzu.yuzu_emu.activities.EmulationActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
        ),
        EmulatorDef(
            "citron", "Citron", listOf("switch"),
            LaunchSpec("org.citron.citron_emu", "org.citron.citron_emu.activities.EmulationActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
        ),
        EmulatorDef(
            "switch_generic", "Emulador de Switch (Abrir con…)", listOf("switch"),
            LaunchSpec("", action = LaunchAction.VIEW, data = "%ROMURI%", chooser = true),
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
            LaunchSpec(
                "com.dsemu.drastic", "com.dsemu.drastic.DraSticActivity",
                LaunchAction.MAIN, extras = mapOf("GAMEPATH" to "%ROM%"),
            ),
        ),
        EmulatorDef(
            "melonds", "melonDS", listOf("nds"),
            LaunchSpec(
                "me.magnum.melonds", "me.magnum.melonds.ui.emulator.EmulatorActivity",
                LaunchAction.MAIN, extras = mapOf("uri" to "%ROMSAF%"),
            ),
        ),
        EmulatorDef(
            "m64plusfz", "M64Plus FZ", listOf("n64"),
            LaunchSpec("org.mupen64plusae.v3.fzurita", "paulscode.android.mupen64plusae.SplashActivity", LaunchAction.VIEW, data = "%ROMSAF%"),
            altPackages = listOf("org.mupen64plusae.v3.fzurita.pro"),
        ),
        EmulatorDef(
            "yabasanshiro_sa", "Yaba Sanshiro 2", listOf("saturn"),
            LaunchSpec(
                "org.devmiyax.yabasanshioro2", "org.uoyabause.android.Yabause",
                LaunchAction.MAIN, extras = mapOf("org.uoyabause.android.FileNameEx" to "%ROMSAF%"),
            ),
            altPackages = listOf("org.devmiyax.yabasanshioro2.pro"),
        ),
        EmulatorDef(
            "mame4droid", "MAME4droid 2024", listOf("arcade", "neogeo"),
            LaunchSpec("com.seleuco.mame4d2024", "com.seleuco.mame4droid.MAME4droid", LaunchAction.VIEW, data = "%ROMSAF%"),
        ),
        EmulatorDef(
            CHOOSER_ID, "Abrir con… (elegir app)", emptyList(),
            LaunchSpec("", action = LaunchAction.VIEW, data = "%ROMURI%", chooser = true),
            notes = "Muestra el selector de Android con todas las apps que pueden abrir el archivo.",
        ),
    )

    /** Emuladores aplicables a un sistema: standalone primero si el sistema los declara, luego cores. */
    fun forSystem(system: GameSystem, custom: List<EmulatorDef>): List<EmulatorDef> {
        val list = mutableListOf<EmulatorDef>()
        custom.filter { it.systems.isEmpty() || system.id in it.systems }.let(list::addAll)
        system.standaloneEmulators.mapNotNull { id -> standalone.firstOrNull { it.id == id } }.let(list::addAll)
        system.retroarchCores.forEach { list += retroarch(it, listOf(system.id)) }
        standalone.filter { it.systems.isEmpty() }.let(list::addAll)
        return list.distinctBy { it.id }
    }
}
