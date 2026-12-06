package com.androemu.launcher.scrape

import com.androemu.launcher.data.AppSettings
import com.androemu.launcher.model.Game
import com.androemu.launcher.model.GameSystem
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import java.io.File
import java.security.MessageDigest
import java.util.zip.CRC32
import java.util.zip.ZipFile
import kotlin.coroutines.coroutineContext

/**
 * Identifica UN solo ROM por su huella (CRC32 / MD5 / SHA1) y propone el nombre oficial.
 *
 * Fuentes, en este orden:
 *  1. Archivos DAT (No-Intro / Redump, formato XML o clrmamepro) que el usuario copie en
 *     `<carpeta de configuración>/dats/` (subcarpetas incluidas). Funciona sin internet.
 *  2. ScreenScraper, solo si hay credenciales de desarrollador en Ajustes › Scraper.
 *
 * Nunca renombra en masa: la pantalla de juegos lo llama para el juego elegido y pide confirmación.
 */
object RomIdentifier {

    data class Hashes(val crc: String, val md5: String, val sha1: String, val size: Long, val fromZip: Boolean)

    data class Match(val officialName: String, val source: String, val hashes: Hashes)

    sealed interface Result {
        data class Found(val match: Match, val newFile: File) : Result
        data class AlreadyOk(val match: Match) : Result
        data class NotFound(val message: String) : Result
    }

    /** Formatos que no se pueden renombrar solos (dependen de otros archivos o el DAT no los cubre). */
    private val multiFile = setOf("cue", "gdi", "m3u", "ccd", "mds", "toc")
    private val noHashMatch = setOf("chd", "cso", "zso", "rvz", "wia", "gcz", "pbp", "nsp", "xci", "wua", "wux", "rpx")

    fun datDir(settings: AppSettings) = File(settings.configDir, "dats")

    suspend fun identify(game: Game, system: GameSystem?, settings: AppSettings, onProgress: (String) -> Unit): Result {
        val file = File(game.path)
        if (!file.isFile) return Result.NotFound("No encuentro el archivo del juego (¿la unidad está conectada?).")
        val ext = file.extension.lowercase()
        if (ext in multiFile) return Result.NotFound(
            "Los .$ext apuntan a otros archivos (.bin, pistas…). Si lo renombro aquí, el juego dejaría de abrir. Use Igir en la PC para estos."
        )
        if (ext in noHashMatch) return Result.NotFound(
            "Los .$ext están comprimidos o convertidos: su huella no coincide con las bases No-Intro/Redump. Use Igir en la PC con el archivo original."
        )

        onProgress("Calculando la huella de ${file.name}…")
        val hashes = hash(file, onProgress)

        val dats = datDir(settings)
        var match: Match? = null
        if (dats.isDirectory) {
            onProgress("Buscando en los DAT…")
            match = searchDats(dats, hashes)
        }
        if (match == null && settings.ssDevId.isNotBlank() && settings.ssDevPassword.isNotBlank()) {
            onProgress("Preguntando a ScreenScraper…")
            match = runCatching { askScreenScraper(file, hashes, system, settings) }.getOrNull()
        }
        if (match == null) {
            val why = buildString {
                append("No encontré esta huella (CRC ${hashes.crc}).")
                if (!dats.isDirectory || dats.listFiles().isNullOrEmpty()) append(" Copie los DAT de No-Intro/Redump en ${dats.absolutePath}.")
                if (settings.ssDevId.isBlank()) append(" ScreenScraper no se usó porque faltan las credenciales de desarrollador.")
                append(" Puede que sea un hack, una traducción o un volcado modificado: en ese caso es normal.")
            }
            return Result.NotFound(why)
        }
        val newFile = targetFile(file, match.officialName)
        return if (newFile.name == file.name) Result.AlreadyOk(match) else Result.Found(match, newFile)
    }

    private val fileExt = Regex("""\.[A-Za-z0-9]{1,4}$""")
    private fun stripExt(name: String) = name.replace(fileExt, "").ifBlank { name }

    /** Nombre nuevo: el oficial + la extensión que ya tenía el archivo (un .zip sigue siendo .zip). */
    fun targetFile(file: File, official: String): File {
        val safe = official.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().trimEnd('.')
        return File(file.parentFile, if (file.extension.isEmpty()) safe else "$safe.${file.extension}")
    }

    private suspend fun hash(file: File, onProgress: (String) -> Unit): Hashes {
        // En un .zip con un solo ROM se usa el CRC guardado dentro (instantáneo) y se calcula el resto del ROM interno.
        if (file.extension.equals("zip", true)) {
            ZipFile(file).use { zip ->
                val entry = zip.entries().asSequence().filter { !it.isDirectory }.maxByOrNull { it.size }
                if (entry != null) {
                    val (md5, sha1) = digest(zip.getInputStream(entry), entry.size, onProgress, null)
                    return Hashes("%08X".format(entry.crc), md5, sha1, entry.size, true)
                }
            }
        }
        val crc = CRC32()
        val (md5, sha1) = digest(file.inputStream(), file.length(), onProgress, crc)
        return Hashes("%08X".format(crc.value), md5, sha1, file.length(), false)
    }

    private suspend fun digest(input: java.io.InputStream, total: Long, onProgress: (String) -> Unit, crc: CRC32?): Pair<String, String> {
        val md5 = MessageDigest.getInstance("MD5")
        val sha1 = MessageDigest.getInstance("SHA-1")
        var read = 0L
        var lastPct = -1
        input.buffered(1 shl 20).use { inp ->
            val buf = ByteArray(1 shl 20)
            while (true) {
                coroutineContext.ensureActive()
                val n = inp.read(buf)
                if (n <= 0) break
                crc?.update(buf, 0, n); md5.update(buf, 0, n); sha1.update(buf, 0, n)
                read += n
                if (total > 32L shl 20) {
                    val pct = (read * 100 / total).toInt()
                    if (pct != lastPct) { lastPct = pct; onProgress("Calculando la huella… $pct %") }
                }
            }
        }
        fun hex(d: MessageDigest) = d.digest().joinToString("") { "%02x".format(it) }
        return hex(md5) to hex(sha1)
    }

    // ---------------------------------------------------------------- DAT
    private val xmlGame = Regex("""<(?:game|machine)\s[^>]*?\bname\s*=\s*"([^"]+)"""")
    private val xmlRom = Regex("""<rom\s[^>]*>""")
    private val cmGame = Regex("""^\s*name\s+"(.+)"\s*$""")
    private val cmRom = Regex("""^\s*rom\s*\(\s*name\s+"([^"]+)"(.*)\)""")

    private fun attr(tag: String, key: String) =
        Regex("""\b$key\s*=\s*"([^"]*)"""").find(tag)?.groupValues?.get(1)
    private fun cmField(rest: String, key: String) =
        Regex("""\b$key\s+([0-9A-Fa-f]+)""").find(rest)?.groupValues?.get(1)

    private fun hashesMatch(h: Hashes, size: String?, crc: String?, md5: String?, sha1: String?): Boolean {
        if (sha1 != null) return sha1.equals(h.sha1, true)
        if (md5 != null) return md5.equals(h.md5, true)
        if (crc != null) return crc.equals(h.crc, true) && (size == null || size.toLongOrNull() == h.size)
        return false
    }

    private suspend fun searchDats(dir: File, h: Hashes): Match? {
        val files = dir.walkTopDown().maxDepth(3).filter { it.isFile && it.extension.lowercase() in setOf("dat", "xml") }.toList()
        for (dat in files) {
            coroutineContext.ensureActive()
            var gameName: String? = null
            var found: String? = null
            dat.bufferedReader().useLines { lines ->
                for (line in lines) {
                    xmlGame.find(line)?.let { gameName = unescape(it.groupValues[1]) }
                    cmGame.find(line)?.let { gameName = it.groupValues[1] }
                    xmlRom.findAll(line).forEach { m ->
                        val tag = m.value
                        if (hashesMatch(h, attr(tag, "size"), attr(tag, "crc"), attr(tag, "md5"), attr(tag, "sha1"))) {
                            found = attr(tag, "name")?.let { stripExt(unescape(it)) } ?: gameName
                        }
                    }
                    cmRom.find(line)?.let { m ->
                        val rest = m.groupValues[2]
                        if (hashesMatch(h, Regex("""\bsize\s+(\d+)""").find(rest)?.groupValues?.get(1), cmField(rest, "crc"), cmField(rest, "md5"), cmField(rest, "sha1"))) {
                            found = stripExt(m.groupValues[1])
                        }
                    }
                    if (found != null) break
                }
            }
            found?.let { return Match(it, "DAT ${dat.nameWithoutExtension}", h) }
        }
        return null
    }

    private fun unescape(s: String) = s.replace("&amp;", "&").replace("&apos;", "'").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">")

    // ---------------------------------------------------------------- ScreenScraper
    private fun askScreenScraper(file: File, h: Hashes, system: GameSystem?, settings: AppSettings): Match? {
        val url = "https://api.screenscraper.fr/api2/jeuInfos.php".toHttpUrl().newBuilder().apply {
            addQueryParameter("devid", settings.ssDevId)
            addQueryParameter("devpassword", settings.ssDevPassword)
            addQueryParameter("softname", "AndroEMU")
            addQueryParameter("output", "json")
            if (settings.ssUser.isNotBlank()) {
                addQueryParameter("ssid", settings.ssUser)
                addQueryParameter("sspassword", settings.ssPassword)
            }
            if ((system?.screenScraperId ?: 0) > 0) addQueryParameter("systemeid", system!!.screenScraperId.toString())
            addQueryParameter("romtype", "rom")
            addQueryParameter("romnom", file.name)
            addQueryParameter("romtaille", h.size.toString())
            addQueryParameter("crc", h.crc)
            addQueryParameter("md5", h.md5)
            addQueryParameter("sha1", h.sha1)
        }.build().toString()
        val (code, body) = Http.get(url)
        if (code != 200) return null
        val jeu = Http.json.parseToJsonElement(body).jsonObject["response"].obj()?.get("jeu").obj() ?: return null
        // Solo se acepta si ScreenScraper reconoció la huella exacta (no una coincidencia por nombre).
        val rom = jeu["rom"].obj() ?: return null
        val sameHash = rom["romsha1"].str()?.equals(h.sha1, true) == true ||
            rom["rommd5"].str()?.equals(h.md5, true) == true ||
            rom["romcrc"].str()?.equals(h.crc, true) == true
        if (!sameHash) return null
        val name = rom["romfilename"].str() ?: return null
        return Match(stripExt(name), "ScreenScraper", h)
    }
}
