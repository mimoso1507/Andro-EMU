package com.androemu.launcher.data

/**
 * Dónde conseguir cada emulador. Andro-EMU no incluye ni descarga APKs por su cuenta:
 * abre la tienda o la web oficial y el usuario confirma la instalación.
 * [play] = paquete en Google Play (se abre con market://), [web] = página oficial.
 */
data class EmulatorSource(val play: String? = null, val web: String? = null, val note: String = "")

object EmulatorSources {
    val retroarch = EmulatorSource(
        web = "https://www.retroarch.com/?page=platforms",
        note = "Descarga la versión Android (64 bits / aarch64). Los cores se bajan dentro: Actualizador en línea › Descargador de cores.",
    )

    val byId: Map<String, EmulatorSource> = mapOf(
        "ppsspp" to EmulatorSource("org.ppsspp.ppsspp", "https://www.ppsspp.org/download/"),
        "ppsspp_gold" to EmulatorSource("org.ppsspp.ppssppgold", "https://www.ppsspp.org/buygold/", "Versión de pago (apoya al autor), igual que la gratuita"),
        "duckstation" to EmulatorSource("com.github.stenzek.duckstation", "https://www.duckstation.org/"),
        "nethersx2" to EmulatorSource(null, "https://github.com/Trixarian/NetherSX2-classic/releases", "Versión comunitaria de AetherSX2 sin anuncios"),
        "dolphin" to EmulatorSource("org.dolphinemu.dolphinemu", "https://dolphin-emu.org/download/", "Para la X5 Pro usa la versión de desarrollo más reciente"),
        "dolphin_mmjr" to EmulatorSource(null, "https://dolphin-emu.org/download/", "Fork no oficial; mejor usa Dolphin oficial"),
        "azahar" to EmulatorSource(null, "https://azahar-emu.org/"),
        "citra" to EmulatorSource(null, null, "Descontinuado; usa Azahar"),
        "citra_mmj" to EmulatorSource(null, null, "Abandonado; usa Azahar"),
        "eden" to EmulatorSource(null, "https://eden-emu.dev/"),
        "fractal" to EmulatorSource(null, "https://github.com/dfdx047/Fractal/releases", "Recomendado para Wii U: fork de Cemu, el más fluido en la X5 Pro"),
        "cemu" to EmulatorSource(null, "https://github.com/SSimco/Cemu/releases", "Port de Cemu para Android (experimental). Mejor usa Fractal"),
        "aps3e_dir" to EmulatorSource(null, "https://github.com/aenu1/aps3e/releases", "Necesita el firmware PS3UPDAT.PUP oficial de PlayStation"),
        "aps3e_iso" to EmulatorSource(null, "https://github.com/aenu1/aps3e/releases"),
        "winlator" to EmulatorSource(null, "https://github.com/coffincolors/winlator/releases", "Winlator Cmod (mejor soporte de mandos)"),
        "redream" to EmulatorSource("io.recompiled.redream", "https://redream.io/download"),
        "flycast" to EmulatorSource("com.flycast.emulator", "https://github.com/flyinghead/flycast/releases"),
        "drastic" to EmulatorSource("com.dsemu.drastic", null, "De pago en Google Play"),
        "melonds" to EmulatorSource(null, "https://github.com/rafaelvcaetano/melonDS-android/releases"),
        "m64plusfz" to EmulatorSource("org.mupen64plusae.v3.fzurita", null),
        "yabasanshiro_sa" to EmulatorSource("org.devmiyax.yabasanshioro2", null),
        "mame4droid" to EmulatorSource("com.seleuco.mame4d2024", "https://github.com/seleuco/MAME4droid-2024/releases"),
        "nes_emu" to EmulatorSource("com.explusalpha.NesEmu", null, "De pago en Google Play. Recomendado para NES"),
        "ines" to EmulatorSource("com.fms.ines.free", null, "Gratis con anuncios"),
        "nesoid" to EmulatorSource(null, null, "Antiguo; mejor NES.emu o iNES"),
        "snes9x_explus" to EmulatorSource("com.explusalpha.Snes9xPlus", null, "Gratis. Recomendado para Super Nintendo"),
        "gbc_emu" to EmulatorSource("com.explusalpha.GbcEmu", null, "De pago en Google Play"),
        "gba_emu" to EmulatorSource("com.explusalpha.GbaEmu", null, "De pago en Google Play"),
        "md_emu" to EmulatorSource("com.explusalpha.MdEmu", null, "De pago en Google Play"),
        "md_emu_cd" to EmulatorSource("com.explusalpha.MdEmu", null, "El mismo MD.emu; necesita BIOS de Sega CD"),
        "saturn_emu" to EmulatorSource("com.explusalpha.SaturnEmu", null, "Necesita BIOS de Saturn"),
        "pce_emu" to EmulatorSource("com.PceEmu", null, "De pago en Google Play"),
        "pce_emu_cd" to EmulatorSource("com.PceEmu", null, "El mismo PCE.emu; necesita BIOS de CD"),
        "neo_emu" to EmulatorSource("com.explusalpha.NeoEmu", null, "De pago en Google Play"),
        "ngp_emu" to EmulatorSource("com.explusalpha.NgpEmu", null),
        "lynx_emu" to EmulatorSource("com.explusalpha.LynxEmu", null),
        "swan_emu" to EmulatorSource("com.explusalpha.SwanEmu", null),
        "msx_emu" to EmulatorSource("com.explusalpha.MsxEmu", null),
        "c64_emu" to EmulatorSource("com.explusalpha.C64Emu", null),
        "pizzaboy_gbc" to EmulatorSource("it.dbtecno.pizzaboypro", null, "De pago en Google Play"),
        "pizzaboy_gba" to EmulatorSource("it.dbtecno.pizzaboygbapro", null, "De pago en Google Play"),
        "pizzaboy_sc" to EmulatorSource("it.dbtecno.pizzaboyscpro", null, "De pago en Google Play"),
    )
}
