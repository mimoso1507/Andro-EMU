package com.androemu.launcher.data

import com.androemu.launcher.model.Game
import com.androemu.launcher.model.GameSystem
import com.androemu.launcher.model.SystemKind

/** Filtros temporales que el usuario aplica desde el menú de opciones de la lista. */
data class GameFilter(
    val text: String = "",
    val onlyFavorites: Boolean = false,
    val genre: String? = null,
    val players: String? = null,
    val onlyUnplayed: Boolean = false,
    val minRating: Float = 0f,
) {
    val active: Boolean get() = text.isNotBlank() || onlyFavorites || genre != null || players != null || onlyUnplayed || minRating > 0f
}

/** Una entrada del carrusel: un sistema real o una colección virtual. */
data class SystemEntry(val system: GameSystem, val count: Int)

object GameQuery {

    fun collectionSystems(lib: LibraryState, s: AppSettings): List<GameSystem> {
        if (s.collectionsPosition == CollectionsPosition.HIDDEN) return emptyList()
        fun col(id: String, name: String, color: String, desc: String) = GameSystem(
            id = id, name = name, shortName = name, color = color, kind = SystemKind.COLLECTION,
            manufacturer = "Colección", folders = emptyList(), description = desc,
        )
        return buildList {
            if (s.showFavoritesCollection) add(col(Collections.FAVORITES, "Favoritos", "#FFC107", "Tus juegos marcados como favoritos."))
            if (s.showRecentCollection) add(col(Collections.RECENT, "Jugados recientemente", "#26C6DA", "Lo último que has jugado."))
            if (s.showAllGamesCollection) add(col(Collections.ALL, "Todos los juegos", "#AB47BC", "Todos los sistemas juntos."))
            if (s.showMostPlayedCollection) add(col(Collections.MOST_PLAYED, "Más jugados", "#EF5350", "Ordenados por partidas."))
            if (s.showNeverPlayedCollection) add(col(Collections.NEVER_PLAYED, "Sin jugar", "#66BB6A", "Juegos que aún no has abierto."))
            lib.collections.forEach { c ->
                add(col(Collections.CUSTOM_PREFIX + c.id, c.name, "#5C6BC0", "Colección personalizada."))
            }
        }
    }

    /** Sistemas visibles en el orden configurado, con colecciones y número de juegos. */
    fun visibleSystems(lib: LibraryState, s: AppSettings): List<SystemEntry> {
        val real = lib.systems.filter { it.id !in s.hiddenSystems }
            .filter { it.kind != SystemKind.ANDROID_APPS || s.showAndroidSystem }
            .map { SystemEntry(it, visibleGames(lib, s, it.id).size) }
            .filter { !s.hideEmptySystems || it.count > 0 }
        val ordered = when (s.sortSystemsBy) {
            "name" -> real.sortedBy { it.system.name.lowercase() }
            "manufacturer" -> real.sortedWith(compareBy({ it.system.manufacturer }, { it.system.year }))
            "year" -> real.sortedBy { it.system.year }
            "custom" -> real.sortedBy { e -> s.systemOrder.indexOf(e.system.id).let { if (it < 0) Int.MAX_VALUE else it } }
            else -> real
        }
        val cols = collectionSystems(lib, s).map { SystemEntry(it, visibleGames(lib, s, it.id).size) }
            .filter { it.count > 0 || it.system.id.startsWith(Collections.CUSTOM_PREFIX) }
        return when (s.collectionsPosition) {
            CollectionsPosition.START -> cols + ordered
            CollectionsPosition.END -> ordered + cols
            CollectionsPosition.HIDDEN -> ordered
        }
    }

    private fun baseVisible(g: Game, s: AppSettings): Boolean {
        if (g.hidden && !s.showHiddenGames) return false
        if (g.offline && !s.showOfflineGames) return false
        if (s.uiMode == UiMode.KID && !g.kidGame) return false
        if (s.showOnlyFavorites && !g.favorite) return false
        if (s.showOnlyScraped && !g.scraped) return false
        return true
    }

    fun visibleGames(lib: LibraryState, s: AppSettings, systemId: String): List<Game> {
        val all = lib.allGames()
        val list = when {
            systemId == Collections.FAVORITES -> all.filter { it.favorite }
            systemId == Collections.RECENT -> all.filter { it.lastPlayed > 0 }.sortedByDescending { it.lastPlayed }.take(s.recentLimit)
            systemId == Collections.ALL -> all
            systemId == Collections.MOST_PLAYED -> all.filter { it.playCount > 0 }.sortedByDescending { it.playCount }.take(100)
            systemId == Collections.NEVER_PLAYED -> all.filter { it.playCount == 0 && !it.isAndroidApp }
            systemId.startsWith(Collections.CUSTOM_PREFIX) -> {
                val c = lib.collections.firstOrNull { it.id == systemId.removePrefix(Collections.CUSTOM_PREFIX) }
                val ids = c?.gameIds?.toSet().orEmpty()
                all.filter { it.id in ids }
            }
            else -> lib.games[systemId].orEmpty()
        }
        return list.filter { baseVisible(it, s) }
    }

    fun sortKeyName(g: Game, s: AppSettings): String {
        val n = g.sortName
        if (!s.ignoreArticles) return n
        val first = n.substringBefore(' ')
        return if (first in s.articles && n.length > first.length + 1) n.substring(first.length + 1) else n
    }

    fun apply(games: List<Game>, sort: SortOrder, filter: GameFilter, s: AppSettings, keepOrder: Boolean = false): List<Game> {
        var list = games
        if (filter.text.isNotBlank()) {
            val q = filter.text.trim().lowercase()
            list = list.filter { it.name.lowercase().contains(q) || it.fileName.lowercase().contains(q) || it.developer.lowercase().contains(q) }
        }
        if (filter.onlyFavorites) list = list.filter { it.favorite }
        if (filter.onlyUnplayed) list = list.filter { it.playCount == 0 }
        filter.genre?.let { g -> list = list.filter { it.genre.contains(g, ignoreCase = true) } }
        filter.players?.let { p -> list = list.filter { it.players == p } }
        if (filter.minRating > 0f) list = list.filter { it.rating >= filter.minRating }
        if (keepOrder) return list

        val byName = compareBy<Game> { sortKeyName(it, s) }
        val comparator: Comparator<Game> = when (sort) {
            SortOrder.NAME_ASC -> byName
            SortOrder.NAME_DESC -> byName.reversed()
            SortOrder.RATING -> compareByDescending<Game> { it.rating }.then(byName)
            SortOrder.RELEASE_NEW -> compareByDescending<Game> { it.releaseYear }.then(byName)
            SortOrder.RELEASE_OLD -> compareBy<Game> { if (it.releaseYear == 0) 9999 else it.releaseYear }.then(byName)
            SortOrder.PLAY_COUNT -> compareByDescending<Game> { it.playCount }.then(byName)
            SortOrder.LAST_PLAYED -> compareByDescending<Game> { it.lastPlayed }.then(byName)
            SortOrder.DEVELOPER -> compareBy<Game> { it.developer.lowercase().ifEmpty { "￿" } }.then(byName)
            SortOrder.GENRE -> compareBy<Game> { it.genre.lowercase().ifEmpty { "￿" } }.then(byName)
            SortOrder.PLAYERS -> compareBy<Game> { it.players.ifEmpty { "￿" } }.then(byName)
            SortOrder.FILE_SIZE -> compareByDescending<Game> { it.fileSize }.then(byName)
            SortOrder.SYSTEM -> compareBy<Game> { it.systemId }.then(byName)
        }
        val sorted = list.sortedWith(comparator)
        return if (s.favoritesFirst) sorted.sortedByDescending { it.favorite } else sorted
    }

    fun genres(games: List<Game>): List<String> = games.flatMap { it.genre.split(',', '/', ';') }
        .map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()

    fun playersOptions(games: List<Game>): List<String> = games.map { it.players }.filter { it.isNotEmpty() }.distinct().sorted()
}
