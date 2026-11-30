package com.androemu.launcher.data

import com.androemu.launcher.model.Game
import com.androemu.launcher.model.GameSystem
import com.androemu.launcher.model.MediaType
import java.io.File

/** Recorre las carpetas de ROMs y devuelve los juegos encontrados por sistema. */
class RomScanner(private val settings: AppSettings, private val extraRoots: List<String> = emptyList()) {

    private val imageExt = listOf("png", "jpg", "jpeg", "webp")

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
        return candidates.map { f -> toGame(system, f) }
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

    private fun toGame(system: GameSystem, f: File): Game {
        val media = HashMap<MediaType, String>()
        if (settings.useLocalArt) findLocalArt(f)?.let { media[MediaType.BOX_FRONT] = it }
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

    private fun findLocalArt(f: File): String? {
        val base = f.nameWithoutExtension
        val parent = f.parentFile ?: return null
        val candidates = buildList {
            imageExt.forEach { e ->
                add(File(parent, "$base.$e"))
                add(File(parent, "images/$base-image.$e"))
                add(File(parent, "images/$base.$e"))
                add(File(parent, "media/covers/$base.$e"))
                add(File(parent, "media/box2dfront/$base.$e"))
            }
        }
        return candidates.firstOrNull { it.isFile }?.absolutePath
    }

    companion object {
        private val TAGS = Regex("""\s*[\(\[][^\)\]]*[\)\]]""")

        /** "Super Juego (USA) (Rev 1) [!]" -> "Super Juego" */
        fun cleanName(raw: String): String {
            val cleaned = raw.replace(TAGS, "").replace('_', ' ').trim()
            return cleaned.ifEmpty { raw }
        }
    }
}
