package com.androemu.launcher.data

import android.content.Context
import com.androemu.launcher.model.ANDROID_SYSTEM_ID
import com.androemu.launcher.model.CustomCollection
import com.androemu.launcher.model.EmulatorDef
import com.androemu.launcher.model.Game
import com.androemu.launcher.model.GameSystem
import com.androemu.launcher.model.SystemKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

/** Ids de las colecciones automáticas. */
object Collections {
    const val FAVORITES = "@favorites"
    const val RECENT = "@recent"
    const val ALL = "@all"
    const val MOST_PLAYED = "@mostplayed"
    const val NEVER_PLAYED = "@neverplayed"
    const val CUSTOM_PREFIX = "@custom:"
}

data class LibraryState(
    val systems: List<GameSystem> = emptyList(),
    val games: Map<String, List<Game>> = emptyMap(),
    val collections: List<CustomCollection> = emptyList(),
    val customEmulators: List<EmulatorDef> = emptyList(),
    val scanning: Boolean = false,
    val lastScanMessage: String = "",
) {
    fun allGames(): List<Game> = games.values.flatten()
    fun findGame(id: String): Game? = games.values.firstNotNullOfOrNull { list -> list.firstOrNull { it.id == id } }
    fun system(id: String): GameSystem? = systems.firstOrNull { it.id == id }
}

class LibraryRepository(
    private val context: Context,
    private val settingsRepo: SettingsRepository,
    private val apps: AndroidAppsSource,
) {
    private val dir = File(context.filesDir, "library").apply { mkdirs() }
    private val collectionsFile = File(context.filesDir, "collections.json")
    private val _state = MutableStateFlow(LibraryState())
    val state: StateFlow<LibraryState> = _state.asStateFlow()

    private val gameListSerializer = ListSerializer(Game.serializer())

    suspend fun loadCached() = withContext(Dispatchers.IO) {
        val systems = loadSystems()
        val games = HashMap<String, List<Game>>()
        systems.forEach { s ->
            val f = File(dir, "${s.id}.json")
            if (f.exists()) runCatching { games[s.id] = AppJson.decodeFromString(gameListSerializer, f.readText()) }
        }
        val cols = runCatching {
            AppJson.decodeFromString(ListSerializer(CustomCollection.serializer()), collectionsFile.readText())
        }.getOrDefault(emptyList())
        _state.value = LibraryState(systems, games, cols, loadCustomEmulators())
    }

    private fun configDir() = File(settingsRepo.current.configDir)

    private fun loadSystems(): List<GameSystem> {
        val custom = runCatching {
            AppJson.decodeFromString(ListSerializer(GameSystem.serializer()), File(configDir(), "custom_systems.json").readText())
        }.getOrDefault(emptyList())
        val merged = LinkedHashMap<String, GameSystem>()
        BuiltInSystems.all.forEach { merged[it.id] = it }
        custom.forEach { merged[it.id] = it }
        merged[ANDROID_SYSTEM_ID] = BuiltInSystems.android
        return merged.values.toList()
    }

    private fun loadCustomEmulators(): List<EmulatorDef> = runCatching {
        AppJson.decodeFromString(ListSerializer(EmulatorDef.serializer()), File(configDir(), "custom_emulators.json").readText())
            .map { it.copy(custom = true) }
    }.getOrDefault(emptyList())

    /** Escanea carpetas y apps; conserva favoritos, metadatos y estadísticas de los juegos ya conocidos. */
    private val scanMutex = Mutex()

    suspend fun rescan() = scanMutex.withLock { rescanLocked() }

    private suspend fun rescanLocked() = withContext(Dispatchers.IO) {
        _state.update { it.copy(scanning = true, lastScanMessage = "Escaneando…") }
        val settings = settingsRepo.current
        val systems = loadSystems()
        val volumes = StorageVolumes.mounted(context)
        val external = StorageVolumes.externalRomRoots(context, settings)
        val found = RomScanner(settings, external).scan(systems.filter { it.kind == SystemKind.ROMS }).toMutableMap()
        if (settings.showAndroidSystem) found[ANDROID_SYSTEM_ID] = runCatching { apps.buildGames(settings) }.getOrDefault(emptyList())

        val old = _state.value.games
        val merged = found.mapValues { (systemId, list) ->
            val known = old[systemId].orEmpty().associateBy { it.id }
            list.map { fresh ->
                val prev = known[fresh.id] ?: return@map fresh
                prev.copy(
                    fileSize = fresh.fileSize,
                    path = fresh.path,
                    fileName = fresh.fileName,
                    media = fresh.media + prev.media.filterValues { java.io.File(it).exists() },
                    name = if (fresh.isAndroidApp && "name" !in prev.lockedFields && !prev.scraped) fresh.name else prev.name,
                    offline = false,
                )
            }
        }.toMutableMap()
        // Juegos de unidades desconectadas: se conservan (favoritos, metadatos, partidas) marcados como "sin conexión".
        var offlineCount = 0
        if (settings.keepOfflineGames) {
            old.forEach { (systemId, list) ->
                if (systemId == ANDROID_SYSTEM_ID) return@forEach
                val present = merged[systemId].orEmpty().map { it.id }.toSet()
                val missing = list.filter { it.id !in present && StorageVolumes.isOnMissingVolume(it.path, volumes) }
                if (missing.isNotEmpty()) {
                    offlineCount += missing.size
                    merged[systemId] = merged[systemId].orEmpty() + missing.map { it.copy(offline = true) }
                }
            }
        }
        val sortedMerged = merged.mapValues { (_, l) -> l.sortedBy { it.sortName } }
        dir.listFiles()?.forEach { it.delete() }
        sortedMerged.forEach { (id, list) -> persist(id, list) }
        val total = sortedMerged.values.sumOf { l -> l.count { !it.offline } }
        _state.update {
            it.copy(
                systems = systems, games = sortedMerged, scanning = false,
                customEmulators = loadCustomEmulators(),
                lastScanMessage = "$total juegos en ${sortedMerged.count { e -> e.value.any { g -> !g.offline } }} sistemas" +
                    (if (external.isNotEmpty()) " · ${external.size} carpetas externas" else "") +
                    (if (offlineCount > 0) " · $offlineCount en unidades desconectadas" else ""),
            )
        }
    }

    /** Refresca solo el sistema Android (apps instaladas/desinstaladas), conservando metadatos. */
    suspend fun refreshApps() = withContext(Dispatchers.IO) {
        val settings = settingsRepo.current
        if (!settings.showAndroidSystem || _state.value.systems.isEmpty()) return@withContext
        val fresh = runCatching { apps.buildGames(settings) }.getOrNull() ?: return@withContext
        val known = _state.value.games[ANDROID_SYSTEM_ID].orEmpty().associateBy { it.id }
        val merged = fresh.map { f -> known[f.id] ?: f }.sortedBy { it.sortName }
        if (merged.map { it.id }.toSet() == known.keys) return@withContext
        _state.update { it.copy(games = it.games + (ANDROID_SYSTEM_ID to merged)) }
        persist(ANDROID_SYSTEM_ID, merged)
    }

    private fun persist(systemId: String, list: List<Game>) {
        runCatching { File(dir, "$systemId.json").writeText(AppJson.encodeToString(gameListSerializer, list)) }
    }

    fun updateGame(id: String, block: (Game) -> Game) {
        var changedSystem: String? = null
        _state.update { st ->
            val newGames = st.games.mapValues { (sys, list) ->
                if (list.none { it.id == id }) list else {
                    changedSystem = sys
                    list.map { if (it.id == id) block(it) else it }
                }
            }
            st.copy(games = newGames)
        }
        changedSystem?.let { sys -> persist(sys, _state.value.games[sys].orEmpty()) }
    }

    fun updateGames(ids: Set<String>, block: (Game) -> Game) {
        _state.update { st -> st.copy(games = st.games.mapValues { (_, l) -> l.map { if (it.id in ids) block(it) else it } }) }
        _state.value.games.forEach { (sys, list) -> if (list.any { it.id in ids }) persist(sys, list) }
    }

    /**
     * Renombra el archivo de UN juego (identificado por su huella) y conserva todo lo suyo:
     * favoritos, partidas jugadas, metadatos, colecciones y medios (que también se renombran
     * si llevaban el nombre del ROM). Devuelve null si todo fue bien, o el error.
     */
    fun renameRomFile(id: String, target: File, officialName: String): String? {
        val game = _state.value.findGame(id) ?: return "El juego ya no está en la biblioteca."
        val src = File(game.path)
        if (!src.isFile) return "No encuentro el archivo original."
        if (target.exists()) return "Ya existe un archivo llamado ${target.name} en esa carpeta."
        if (!src.renameTo(target)) return "Android no dejó renombrar el archivo (¿unidad de solo lectura o sin permiso de archivos?)."
        val oldBase = src.nameWithoutExtension
        val newBase = target.nameWithoutExtension
        val newMedia = game.media.mapValues { (_, path) ->
            val f = File(path)
            if (f.isFile && f.nameWithoutExtension == oldBase) {
                val nf = File(f.parentFile, "$newBase.${f.extension}")
                if (!nf.exists() && f.renameTo(nf)) nf.absolutePath else path
            } else path
        }
        val newId = target.absolutePath
        val keepName = game.scraped || "name" in game.lockedFields
        _state.update { st ->
            st.copy(games = st.games.mapValues { (_, list) ->
                list.map {
                    if (it.id != id) it else it.copy(
                        id = newId, path = newId, fileName = target.name, media = newMedia,
                        name = if (keepName) it.name else RomScanner.cleanName(officialName),
                    )
                }.sortedBy { it.sortName }
            })
        }
        persist(game.systemId, _state.value.games[game.systemId].orEmpty())
        if (_state.value.collections.any { id in it.gameIds }) {
            saveCollections(_state.value.collections.map { c -> c.copy(gameIds = c.gameIds.map { g -> if (g == id) newId else g }) })
        }
        return null
    }

    fun markPlayed(id: String) = updateGame(id) { it.copy(playCount = it.playCount + 1, lastPlayed = System.currentTimeMillis()) }

    fun toggleFavorite(id: String) = updateGame(id) { it.copy(favorite = !it.favorite) }

    // --- Colecciones propias ---
    fun createCollection(name: String): CustomCollection {
        val c = CustomCollection(id = "c" + System.currentTimeMillis(), name = name)
        saveCollections(_state.value.collections + c)
        return c
    }

    fun renameCollection(id: String, name: String) =
        saveCollections(_state.value.collections.map { if (it.id == id) it.copy(name = name) else it })

    fun deleteCollection(id: String) = saveCollections(_state.value.collections.filterNot { it.id == id })

    fun toggleInCollection(collectionId: String, gameId: String) = saveCollections(
        _state.value.collections.map { c ->
            if (c.id != collectionId) c
            else if (gameId in c.gameIds) c.copy(gameIds = c.gameIds - gameId) else c.copy(gameIds = c.gameIds + gameId)
        }
    )

    private fun saveCollections(list: List<CustomCollection>) {
        _state.update { it.copy(collections = list) }
        runCatching { collectionsFile.writeText(AppJson.encodeToString(ListSerializer(CustomCollection.serializer()), list)) }
    }

    /** Borra metadatos y medios descargados de todos los juegos (no toca los ROMs). */
    fun clearScrapedData() {
        _state.update { st ->
            st.copy(games = st.games.mapValues { (_, l) ->
                l.map { it.copy(scraped = false, description = "", developer = "", publisher = "", genre = "", players = "", releaseYear = 0, rating = 0f, media = emptyMap()) }
            })
        }
        _state.value.games.forEach { (s, l) -> persist(s, l) }
    }
}
