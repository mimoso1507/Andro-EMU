package com.androemu.launcher.data

import java.io.File
import java.security.MessageDigest

/**
 * Lista de BIOS conocidas con su MD5 de referencia (listas públicas de libretro).
 * Andro-EMU no descarga BIOS: solo comprueba si las que el usuario copió de su consola son correctas.
 */
data class BiosFile(
    val systemId: String,
    val file: String,
    val md5: String,
    val required: Boolean,
    val note: String = "",
)

enum class BiosStatus(val label: String) { OK("Correcta"), WRONG_MD5("MD5 distinto"), MISSING("Falta"), FOUND("Encontrada") }

data class BiosResult(val bios: BiosFile, val status: BiosStatus, val path: String?)

object BiosCatalog {

    val all: List<BiosFile> = listOf(
        BiosFile("psx", "scph5501.bin", "490f666e1afb15b7362b406ed1cea246", true, "PS1 América"),
        BiosFile("psx", "scph5500.bin", "8dd7d5296a650fac7319bce665a6a53c", false, "PS1 Japón"),
        BiosFile("psx", "scph5502.bin", "32736f17079d0b2b7024407c39bd3050", false, "PS1 Europa"),
        BiosFile("psx", "scph1001.bin", "924e392ed05558ffdb115408c263dccf", false, "PS1 América (alternativa)"),
        BiosFile("psx", "psxonpsp660.bin", "c53ca5908936d412331790f4426c6c33", false, "Alternativa para PCSX-ReARMed/SwanStation"),
        BiosFile("ps2", "(cualquier BIOS de tu PS2)", "", true, "NetherSX2: se elige dentro del emulador al primer arranque"),
        BiosFile("ps3", "PS3UPDAT.PUP", "", true, "Firmware oficial gratuito de la web de PlayStation; se instala dentro de aPS3e"),
        BiosFile("dreamcast", "dc/dc_boot.bin", "e10c53c2f8b90bab96ead2d368858623", true, "Flycast / Redream"),
        BiosFile("dreamcast", "dc/dc_flash.bin", "0a93f7940c455905bea6e392dfde92a4", false, "Flycast"),
        BiosFile("saturn", "saturn_bios.bin", "af5828fdff51384f99b3c4926be27762", false, "YabaSanshiro (opcional, mejora compatibilidad)"),
        BiosFile("segacd", "bios_CD_U.bin", "2efd74e3232ff260e371b99f84024f7f", true, "Sega CD América"),
        BiosFile("segacd", "bios_CD_E.bin", "e66fa1dc5820d254611fdcdba0662372", false, "Mega-CD Europa"),
        BiosFile("segacd", "bios_CD_J.bin", "278a9397d192149e84e820ac621a8edd", false, "Mega-CD Japón"),
        BiosFile("gba", "gba_bios.bin", "a860e8c0b6d573d191e4ec7db1b1e4f6", false, "Opcional (mGBA trae una propia)"),
        BiosFile("nds", "bios7.bin", "df692a80a5b1bc90728bc3dfc76cd948", false, "melonDS (opcional)"),
        BiosFile("nds", "bios9.bin", "a392174eb3e572fed6447e956bde4b25", false, "melonDS (opcional)"),
        BiosFile("nds", "firmware.bin", "", false, "melonDS (opcional)"),
        BiosFile("nes", "disksys.rom", "ca30b50f880eb660a320674ed365ef7a", false, "Solo para Famicom Disk System"),
        BiosFile("pcengine", "syscard3.pce", "38179df8f4ac870017db21ebcbf53114", false, "Solo para PC Engine CD"),
        BiosFile("neogeo", "neogeo.zip", "", true, "Va junto a los ROMs o en system (la versión depende del romset de FBNeo)"),
        BiosFile("arcade", "neogeo.zip", "", false, "Para juegos de Neo Geo en la carpeta arcade"),
        BiosFile("switch", "prod.keys", "", true, "Claves de TU consola; se instalan dentro de Eden"),
        BiosFile("n3ds", "(sin BIOS)", "", false, "Azahar no necesita BIOS para juegos descifrados"),
    )

    fun forSystem(id: String) = all.filter { it.systemId == id }

    /** Carpetas donde se buscan las BIOS. */
    fun searchDirs(s: AppSettings): List<File> = buildList {
        s.biosDirs.forEach { add(File(it.replace("%RAPKG%", s.retroarchPackage))) }
        add(File(s.configDir, "bios"))
        s.romRoots.forEach { add(File(it, "bios")) }
    }.distinctBy { it.absolutePath }

    fun md5(f: File): String = runCatching {
        val md = MessageDigest.getInstance("MD5")
        f.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) { val n = input.read(buf); if (n <= 0) break; md.update(buf, 0, n) }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    }.getOrDefault("")

    fun check(s: AppSettings, systems: Collection<String>? = null): List<BiosResult> {
        val dirs = searchDirs(s)
        return all.filter { systems == null || it.systemId in systems }
            .filter { !it.file.startsWith("(") }
            .map { b ->
                val found = dirs.map { File(it, b.file) }.firstOrNull { it.isFile }
                    ?: dirs.map { File(it, b.file.substringAfterLast('/')) }.firstOrNull { it.isFile }
                when {
                    found == null -> BiosResult(b, BiosStatus.MISSING, null)
                    b.md5.isBlank() -> BiosResult(b, BiosStatus.FOUND, found.absolutePath)
                    md5(found).equals(b.md5, true) -> BiosResult(b, BiosStatus.OK, found.absolutePath)
                    else -> BiosResult(b, BiosStatus.WRONG_MD5, found.absolutePath)
                }
            }
    }
}
