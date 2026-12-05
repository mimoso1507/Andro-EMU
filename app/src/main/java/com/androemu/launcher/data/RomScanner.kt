package com.androemu.launcher.data

import com.androemu.launcher.model.Game
import com.androemu.launcher.model.GameSystem
import com.androemu.launcher.model.MediaType
import java.io.File

/** Recorre las carpetas de ROMs y devuelve los juegos encontrados por sistema. */
class RomScanner(private val settings: AppSettings, private val extraRoots: List<String> = emptyList()) {


    fun scan(systems: List<GameSystem>): Map<String, List<Game>> {
        val result = HashMap<String, MutableList<Game>>()
        val byFolder = HashMap<String, GameSystem>()
        systems.forEach { s -> s.folders.forEach { byFolder.putIfAbsent(it.lowercase(), s) } }

        for (root in (settings.romRoots + extraRoots).distinct()) {
            val rootDir = File(root)
            val children = rootDir.listFiles() ?: continue
            for (dir in children) {
                if (!dir.isDirectory) continue
                val system = byFolder[dir.name.lowercase()] ?: continue
                val games = scanSystemDir(system, dir)
                result.getOrPut(system.id) { mutableListOf() }.addAll(games)
            }
        }
        return result.mapValues { (_, v) -> v.distinctBy { it.id } }
    }

    private fun scanSystemDir(system: GameSystem, dir: File): List<Game> {
        val files = mutableListOf<File>()
        val accepted = system.extensions.map { it.lowercase() }.toSet()
        collect(dir, 0, files, accepted)
        var candidates = files.filter { f ->
            val ext = f.extension.lowercase()
            accepted.isEmpty() && ext in setOf("zip", "7z") || ext in accepted || (f.isDirectory && "ps3" in accepted)
        }
        if (settings.hideMultiDiscFiles) candidates = hideReferencedFiles(candidates)
        return candidates.map { f -> toGame(system, f, dir) }
    }

    private fun collect(dir: File, depth: Int, out: MutableList<File>, accepted: Set<String>) {
        val list = dir.listFiles() ?: return
        for (f in list) {
            if (!settings.scanHiddenFiles && f.name.startsWith(".")) continue
            if (f.isDirectory) {
                if (f.name.lowercase() in settings.ignoredFolders.map { it.lowercase() }) continue
                // Juegos en carpeta (PS3/Windows/ScummVM): una carpeta con extensión aceptada cuenta como juego.
                if (f.extension.lowercase() in accepted) { out += f; continue }
                // Juego de PS3 descomprimido en carpeta (contiene PS3_GAME o PS3_DISC.SFB).
                if ("ps3" in accepted && (File(f, "PS3_GAME").isDirectory || File(f, "PS3_DISC.SFB").isFile)) { out += f; continue }
                if (settings.scanSubfolders && depth < settings.maxScanDepth) collect(f, depth + 1, out, accepted)
            } else {
                out += f
            }
        }
    }

    /** Oculta los .cue/.bin/.chd referenciados por un .m3u y los .bin de un .cue/.gdi. */
    private fun hideReferencedFiles(files: List<File>): List<File> {
        val hidden = HashSet<String>()
        files.filter { it.extension.equals("m3u", true) || it.extension.equals("cue", true) || it.extension.equals("gdi", true) }
            .forEach { list ->
                runCatching {
                    list.readLines().forEach { line ->
                        val trimmed = line.trim()
                        val ref = when {
                            list.extension.equals("m3u", true) -> trimmed.takeIf { it.isNotEmpty() && !it.startsWith("#") }
                            trimmed.startsWith("FILE", true) -> trimmed.substringAfter('"', "").substringBefore('"', "")
                                .ifEmpty { null }
                            list.extension.equals("gdi", true) -> trimmed.split(Regex("\\s+")).getOrNull(4)?.trim('"')
                            else -> null
                        }
                        if (ref != null) hidden += File(list.parentFile, ref).absolutePath
                    }
                }
            }
        return files.filter { it.absolutePath !in hidden }
    }

    private fun toGame(system: GameSystem, f: File, systemDir: File): Game {
        val media = if (settings.useLocalArt) mediaFinder.find(system.id, f, systemDir) else emptyMap()
        return Game(
            id = f.absolutePath,
            systemId = system.id,
            path = f.absolutePath,
            fileName = f.name,
            name = cleanName(f.nameWithoutExtension),
            fileSize = if (f.isFile) f.length() else 0L,
            media = media,
        )
    }

    private val mediaFinder = LocalMediaFinder(
        listOfNotNull(settings.mediaDir.ifBlank { null }, File(settings.configDir, "media").absolutePath).map(::File),
    )

    companion object {
        private val TAGS = Regex("""\s*[\(\[][^\)\]]*[\)\]]""")

        /** "Super Juego (USA) (Rev 1) [!]" -> "Super Juego" */
        fun cleanName(raw: String): String {
            val cleaned = raw.replace(TAGS, "").replace('_', ' ').trim()
            return cleaned.ifEmpty { raw }
        }
    }
}

/**
 * Asigna imágenes y vídeos locales a un juego si coinciden con el nombre del ROM. Busca:
 *  - junto al ROM: `juego.png`, `juego.mp4`
 *  - `<carpeta>/<tipo>/juego.ext` y `<carpeta>/media/<tipo>/juego.ext` (carpeta del ROM y del sistema)
 *  - estilo clásico: `images/juego-image.png`, `images/juego-marquee.png`, `videos/juego-video.mp4`
 *  - carpeta global: `<medios>/<sistema>/<tipo>/juego.ext`
 * Cada carpeta se lista una sola vez y se guarda en caché (rápido con miles de juegos en disco USB).
 */
class LocalMediaFinder(private val globalRoots: List<File>) {

    private val imageExt = setOf("png", "jpg", "jpeg", "jfif", "webp", "gif", "bmp", "heic", "heif", "avif")
    private val videoExt = setOf("mp4", "m4v", "mkv", "webm", "avi", "mov", "3gp", "ts")

    private val typeFolders: Map<MediaType, List<String>> = mapOf(
        MediaType.BOX_FRONT to listOf("covers", "box2dfront", "boxart", "box_front", "boxfront", "cover", "boxes", "3dboxes", "box3d", "miximages", "mixrbv2", "thumbnails"),
        MediaType.BOX_BACK to listOf("backcovers", "box2dback", "box_back", "boxback"),
        MediaType.SCREENSHOT to listOf("screenshots", "screenshot", "snaps", "snap", "snapshots", "ss"),
        MediaType.TITLE_SCREEN to listOf("titlescreens", "titles", "title_screen", "titlescreen"),
        MediaType.LOGO to listOf("wheel", "wheels", "logos", "logo"),
        MediaType.MARQUEE to listOf("marquees", "marquee"),
        MediaType.FANART to listOf("fanart", "fanarts", "backgrounds", "background"),
        MediaType.VIDEO to listOf("videos", "video", "snap", "snaps"),
    )

    /** carpeta -> (nombre sin extensión en minúsculas -> archivos) */
    private val cache = HashMap<String, Map<String, List<File>>>()

    private fun index(dir: File): Map<String, List<File>> = cache.getOrPut(dir.absolutePath) {
        dir.listFiles()?.filter { it.isFile }?.groupBy { it.nameWithoutExtension.lowercase() } ?: emptyMap()
    }

    private fun lookup(dir: File, name: String, video: Boolean): File? {
        val exts = if (video) videoExt else imageExt
        return index(dir)[name.lowercase()]?.firstOrNull { it.extension.lowercase() in exts }
    }

    fun find(systemId: String, rom: File, systemDir: File): Map<MediaType, String> {
        val base = rom.nameWithoutExtension
        val bases = listOfNotNull(base, rom.name.takeIf { rom.isDirectory }).distinct()
        val dirs = listOfNotNull(rom.parentFile, systemDir).distinctBy { it.absolutePath }
        val out = LinkedHashMap<MediaType, String>()
        fun put(t: MediaType, f: File?) { if (f != null && t !in out) out[t] = f.absolutePath }

        for (d in dirs) {
            for (b in bases) {
                put(MediaType.BOX_FRONT, lookup(d, b, false))
                put(MediaType.VIDEO, lookup(d, b, true))
                put(MediaType.BOX_FRONT, lookup(File(d, "images"), "$b-image", false) ?: lookup(File(d, "images"), "$b-thumbnail", false) ?: lookup(File(d, "images"), b, false))
                put(MediaType.MARQUEE, lookup(File(d, "images"), "$b-marquee", false))
                put(MediaType.VIDEO, lookup(File(d, "videos"), "$b-video", true))
                typeFolders.forEach { (type, folders) ->
                    val video = type == MediaType.VIDEO
                    folders.forEach { fo ->
                        put(type, lookup(File(d, fo), b, video))
                        put(type, lookup(File(d, "media/$fo"), b, video))
                    }
                }
            }
        }
        for (g in globalRoots) {
            val sysDir = File(g, systemId)
            typeFolders.forEach { (type, folders) ->
                folders.forEach { fo -> bases.forEach { b -> put(type, lookup(File(sysDir, fo), b, type == MediaType.VIDEO)) } }
            }
        }
        return out
    }
}
