package com.androemu.launcher.scrape

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.androemu.launcher.data.AppScraperSource
import com.androemu.launcher.data.AppSettings
import com.androemu.launcher.data.LibraryRepository
import com.androemu.launcher.data.ScraperSource
import com.androemu.launcher.data.SettingsRepository
import com.androemu.launcher.model.Game
import com.androemu.launcher.model.MediaType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

data class ScrapeProgress(
    val running: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val found: Int = 0,
    val failed: Int = 0,
    val current: String = "",
    val log: List<String> = emptyList(),
)

class ScrapeManager(
    private val context: Context,
    private val settingsRepo: SettingsRepository,
    private val library: LibraryRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private val _progress = MutableStateFlow(ScrapeProgress())
    val progress: StateFlow<ScrapeProgress> = _progress.asStateFlow()

    private val screenScraper = ScreenScraperClient()
    private val tgdb = TheGamesDbClient()
    private val sgdb = SteamGridDbClient()
    private val igdb = IgdbClient()

    fun mediaRoot(settings: AppSettings): File =
        if (settings.mediaDir.isNotBlank()) File(settings.mediaDir)
        else File(context.getExternalFilesDir(null) ?: context.filesDir, "media")

    /**
     * Copia un archivo elegido con el navegador (imagen o vídeo, cualquier formato) como medio del
     * juego. Se guarda renombrado con el nombre del ROM: `<medios>/<sistema>/<tipo>/<rom>.<ext>`,
     * se borran versiones anteriores de ese medio con otra extensión y el juego queda apuntando a él.
     */
    fun importMedia(game: Game, type: MediaType, uri: android.net.Uri, settings: AppSettings): File {
        val cr = context.contentResolver
        val mime = cr.getType(uri)
        val display = cr.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
        val ext = (android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
            ?: display?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() }
            ?: if (type == MediaType.VIDEO) "mp4" else "png").lowercase().let { if (it == "jpeg") "jpg" else it }
        val safeName = File(game.path).nameWithoutExtension.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val dir = File(mediaRoot(settings), "${game.systemId}/${type.name.lowercase()}").apply { mkdirs() }
        val target = File(dir, "$safeName.$ext")
        val tmp = File(dir, ".$safeName.tmp")
        cr.openInputStream(uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it) } }
        dir.listFiles()?.filter { it.isFile && it.nameWithoutExtension == safeName && it.name != target.name }?.forEach { it.delete() }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) { tmp.copyTo(target, overwrite = true); tmp.delete() }
        library.updateGame(game.id) { it.copy(media = it.media + (type to target.absolutePath)) }
        return target
    }

    fun cancel() {
        job?.cancel()
        _progress.update { it.copy(running = false, log = (it.log + "Cancelado por el usuario").takeLast(200)) }
    }

    fun start(games: List<Game>) {
        if (_progress.value.running) return
        val settings = settingsRepo.current
        if (settings.scrapeOnlyWifi && !onWifi()) {
            _progress.value = ScrapeProgress(log = listOf("Solo Wi-Fi está activado y no hay Wi-Fi."))
            return
        }
        val todo = if (settings.scrapeOnlyMissing) games.filter { !it.scraped || it.media.isEmpty() } else games
        _progress.value = ScrapeProgress(running = true, total = todo.size, log = listOf("Scrapeando ${todo.size} juegos…"))
        job = scope.launch {
            val sem = Semaphore(settings.scrapeThreads.coerceIn(1, 4))
            val done = AtomicInteger(0)
            val jobs = todo.map { game ->
                launch {
                    sem.withPermit {
                        if (!isActive) return@withPermit
                        _progress.update { it.copy(current = game.name) }
                        val ok = scrapeOne(game, settings)
                        val n = done.incrementAndGet()
                        _progress.update {
                            it.copy(
                                done = n,
                                found = it.found + if (ok == null) 1 else 0,
                                failed = it.failed + if (ok != null) 1 else 0,
                                log = if (ok != null) (it.log + "✗ ${game.name}: $ok").takeLast(200) else it.log,
                            )
                        }
                        delay(settings.scrapeDelayMs.toLong())
                    }
                }
            }
            jobs.forEach { it.join() }
            _progress.update { it.copy(running = false, current = "", log = (it.log + "Terminado: ${it.found} encontrados, ${it.failed} sin resultado").takeLast(200)) }
        }
    }

    /** Devuelve null si fue bien o el motivo del fallo. */
    private suspend fun scrapeOne(game: Game, settings: AppSettings): String? {
        val system = library.state.value.system(game.systemId) ?: return "sistema desconocido"
        val clients: List<ScraperClient> = if (game.isAndroidApp) when (settings.appScraperSource) {
            AppScraperSource.STEAMGRIDDB -> listOf(sgdb)
            AppScraperSource.IGDB -> listOf(igdb)
            AppScraperSource.BOTH -> listOf(igdb, sgdb)
            AppScraperSource.NONE -> return "scraper de apps desactivado"
        } else when (settings.scraperSource) {
            ScraperSource.SCREENSCRAPER -> listOf(screenScraper)
            ScraperSource.THEGAMESDB -> listOf(tgdb)
        }
        var merged: ScrapeResult? = null
        var lastError: String? = null
        for (client in clients) {
            var attempt = 0
            while (attempt <= settings.scrapeRetries) {
                try {
                    val r = client.scrape(game, system, settings)
                    if (r != null) merged = merge(merged, r)
                    break
                } catch (e: Exception) {
                    lastError = "${client.name}: ${e.message}"
                    attempt++
                    if (attempt <= settings.scrapeRetries) delay(1500L * attempt)
                }
            }
        }
        val result = merged ?: return lastError ?: "no encontrado"
        applyResult(game, result, settings)
        return null
    }

    private fun merge(a: ScrapeResult?, b: ScrapeResult): ScrapeResult = if (a == null) b else ScrapeResult(
        name = a.name ?: b.name, description = a.description ?: b.description, developer = a.developer ?: b.developer,
        publisher = a.publisher ?: b.publisher, genre = a.genre ?: b.genre, players = a.players ?: b.players,
        year = a.year ?: b.year, rating = a.rating ?: b.rating, media = b.media + a.media,
    )

    private fun applyResult(game: Game, r: ScrapeResult, s: AppSettings) {
        val root = mediaRoot(s)
        val downloaded = HashMap<MediaType, String>()
        for ((type, url) in r.media) {
            if (type !in s.scrapeMedia && !(game.isAndroidApp && type == MediaType.BOX_FRONT)) continue
            if (!s.overwriteMedia && game.media[type]?.let { File(it).exists() } == true) continue
            val ext = url.substringAfterLast('.', "png").substringBefore('?').substringBefore('&').take(4)
                .let { if (it.length in 3..4 && it.all(Char::isLetterOrDigit)) it else if (type == MediaType.VIDEO) "mp4" else "png" }
            val safeName = File(game.path).nameWithoutExtension.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val target = File(root, "${game.systemId}/${type.name.lowercase()}/$safeName.$ext")
            runCatching { Http.download(url, target); downloaded[type] = target.absolutePath }
        }
        library.updateGame(game.id) { g ->
            fun <T> pick(field: String, enabled: Boolean, current: T, new: T?, empty: (T) -> Boolean): T {
                if (!enabled || new == null || field in g.lockedFields) return current
                return if (s.overwriteMetadata || empty(current)) new else current
            }
            g.copy(
                name = if (s.scrapeName && !g.isAndroidApp && r.name != null && "name" !in g.lockedFields &&
                    (s.overwriteMetadata || !g.scraped)
                ) r.name else g.name,
                description = pick("description", s.scrapeDescription, g.description, r.description) { it.isBlank() },
                developer = pick("developer", s.scrapeDeveloper, g.developer, r.developer) { it.isBlank() },
                publisher = pick("publisher", s.scrapePublisher, g.publisher, r.publisher) { it.isBlank() },
                genre = pick("genre", s.scrapeGenre, g.genre, r.genre) { it.isBlank() || it == "Juego" || it == "App" },
                players = pick("players", s.scrapePlayers, g.players, r.players) { it.isBlank() },
                releaseYear = pick("releaseYear", s.scrapeReleaseDate, g.releaseYear, r.year) { it == 0 },
                rating = pick("rating", s.scrapeRating, g.rating, r.rating) { it == 0f },
                media = g.media + downloaded,
                scraped = true,
            )
        }
    }

    private fun onWifi(): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }
}
