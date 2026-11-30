package com.androemu.launcher.scrape

import com.androemu.launcher.data.AppSettings
import com.androemu.launcher.model.Game
import com.androemu.launcher.model.GameSystem
import com.androemu.launcher.model.MediaType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.CRC32

data class ScrapeResult(
    val name: String? = null,
    val description: String? = null,
    val developer: String? = null,
    val publisher: String? = null,
    val genre: String? = null,
    val players: String? = null,
    val year: Int? = null,
    /** 0..1 */
    val rating: Float? = null,
    val media: Map<MediaType, String> = emptyMap(),
)

interface ScraperClient {
    val name: String
    /** null = no encontrado. Lanza excepción en errores de red/credenciales. */
    fun scrape(game: Game, system: GameSystem, settings: AppSettings): ScrapeResult?
}

internal object Http {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun get(url: String, headers: Map<String, String> = emptyMap()): Pair<Int, String> {
        val req = Request.Builder().url(url).header("User-Agent", "AndroEMU/0.1").apply {
            headers.forEach { (k, v) -> header(k, v) }
        }.build()
        client.newCall(req).execute().use { r -> return r.code to (r.body?.string() ?: "") }
    }

    fun post(url: String, body: String, headers: Map<String, String> = emptyMap()): Pair<Int, String> {
        val req = Request.Builder().url(url).post(body.toRequestBody()).header("User-Agent", "AndroEMU/0.1").apply {
            headers.forEach { (k, v) -> header(k, v) }
        }.build()
        client.newCall(req).execute().use { r -> return r.code to (r.body?.string() ?: "") }
    }

    fun postForm(url: String, form: Map<String, String>): Pair<Int, String> {
        val body = FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build()
        val req = Request.Builder().url(url).post(body).build()
        client.newCall(req).execute().use { r -> return r.code to (r.body?.string() ?: "") }
    }

    fun download(url: String, target: File, headers: Map<String, String> = emptyMap()) {
        val req = Request.Builder().url(url).header("User-Agent", "AndroEMU/0.1").apply {
            headers.forEach { (k, v) -> header(k, v) }
        }.build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code} al descargar")
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, target.name + ".part")
            r.body!!.byteStream().use { input -> tmp.outputStream().use { input.copyTo(it) } }
            if (!tmp.renameTo(target)) { tmp.copyTo(target, true); tmp.delete() }
        }
    }
}

internal fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
internal fun JsonElement?.obj(): JsonObject? = this as? JsonObject
internal fun JsonElement?.arr(): JsonArray? = this as? JsonArray
internal fun yearOf(date: String?): Int? = date?.let { Regex("(19|20)\\d\\d").find(it)?.value?.toIntOrNull() }

object Hashing {
    data class Hashes(val crc: String, val md5: String)

    fun compute(file: File, maxBytes: Long): Hashes? {
        if (!file.isFile || file.length() > maxBytes) return null
        val crc = CRC32()
        val md5 = MessageDigest.getInstance("MD5")
        file.inputStream().buffered().use { input ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                crc.update(buf, 0, n)
                md5.update(buf, 0, n)
            }
        }
        return Hashes(
            crc = "%08X".format(crc.value),
            md5 = md5.digest().joinToString("") { "%02x".format(it) },
        )
    }
}

// ------------------------------------------------------------------------------------------
// ScreenScraper (https://www.screenscraper.fr) — requiere credenciales de desarrollador propias
// y, opcionalmente, la cuenta de usuario para tener más hilos/cuota.
// ------------------------------------------------------------------------------------------
class ScreenScraperClient : ScraperClient {
    override val name = "ScreenScraper"

    override fun scrape(game: Game, system: GameSystem, settings: AppSettings): ScrapeResult? {
        if (settings.ssDevId.isBlank() || settings.ssDevPassword.isBlank()) {
            throw IOException("Faltan las credenciales de desarrollador de ScreenScraper (Ajustes › Scraper)")
        }
        val file = File(game.path)
        val url = "https://api.screenscraper.fr/api2/jeuInfos.php".toHttpUrl().newBuilder().apply {
            addQueryParameter("devid", settings.ssDevId)
            addQueryParameter("devpassword", settings.ssDevPassword)
            addQueryParameter("softname", "AndroEMU")
            addQueryParameter("output", "json")
            if (settings.ssUser.isNotBlank()) {
                addQueryParameter("ssid", settings.ssUser)
                addQueryParameter("sspassword", settings.ssPassword)
            }
            if (system.screenScraperId > 0) addQueryParameter("systemeid", system.screenScraperId.toString())
            addQueryParameter("romtype", "rom")
            addQueryParameter("romnom", game.fileName)
            if (file.isFile) addQueryParameter("romtaille", file.length().toString())
            if (settings.scrapeUseHash) {
                Hashing.compute(file, settings.scrapeMaxHashMb * 1024L * 1024L)?.let {
                    addQueryParameter("crc", it.crc)
                    addQueryParameter("md5", it.md5)
                }
            }
        }.build().toString()

        val (code, body) = Http.get(url)
        when (code) {
            404 -> return null
            401, 403 -> throw IOException("ScreenScraper rechazó las credenciales (HTTP $code)")
            423, 426, 429, 430, 431 -> throw IOException("ScreenScraper: cuota o servidor no disponible (HTTP $code)")
        }
        if (code != 200) throw IOException("ScreenScraper HTTP $code")
        val root = runCatching { Http.json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val jeu = root["response"].obj()?.get("jeu").obj() ?: return null

        val regions = settings.scrapeRegions.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        val lang = settings.scrapeLanguage

        fun byRegion(arr: JsonArray?): String? {
            val items = arr?.mapNotNull { it.obj() } ?: return null
            for (r in regions) items.firstOrNull { it["region"].str() == r }?.let { return it["text"].str() }
            return items.firstOrNull()?.get("text").str()
        }
        fun byLang(arr: JsonArray?): String? {
            val items = arr?.mapNotNull { it.obj() } ?: return null
            return (items.firstOrNull { it["langue"].str() == lang } ?: items.firstOrNull { it["langue"].str() == "en" } ?: items.firstOrNull())
                ?.get("text").str()
        }

        val genres = jeu["genres"].arr()?.mapNotNull { g -> byLang(g.obj()?.get("noms").arr()) }?.take(3)?.joinToString(", ")
        val medias = jeu["medias"].arr()?.mapNotNull { it.obj() }.orEmpty()
        fun media(vararg types: String): String? {
            for (t in types) {
                val ofType = medias.filter { it["type"].str() == t }
                if (ofType.isEmpty()) continue
                for (r in regions) ofType.firstOrNull { it["region"].str() == r }?.let { return it["url"].str() }
                return ofType.first()["url"].str()
            }
            return null
        }
        val mediaMap = buildMap<MediaType, String> {
            media("box-2D")?.let { put(MediaType.BOX_FRONT, it) }
            media("box-2D-back")?.let { put(MediaType.BOX_BACK, it) }
            media("ss")?.let { put(MediaType.SCREENSHOT, it) }
            media("sstitle")?.let { put(MediaType.TITLE_SCREEN, it) }
            media("wheel-hd", "wheel")?.let { put(MediaType.LOGO, it) }
            media("fanart")?.let { put(MediaType.FANART, it) }
            media("screenmarquee", "marquee")?.let { put(MediaType.MARQUEE, it) }
            media("video-normalized", "video")?.let { put(MediaType.VIDEO, it) }
        }
        return ScrapeResult(
            name = byRegion(jeu["noms"].arr()),
            description = byLang(jeu["synopsis"].arr()),
            developer = jeu["developpeur"].obj()?.get("text").str(),
            publisher = jeu["editeur"].obj()?.get("text").str(),
            genre = genres,
            players = jeu["joueurs"].obj()?.get("text").str(),
            year = yearOf(byRegion(jeu["dates"].arr())),
            rating = jeu["note"].obj()?.get("text").str()?.toFloatOrNull()?.let { it / 20f },
            media = mediaMap,
        )
    }
}

// ------------------------------------------------------------------------------------------
// TheGamesDB (https://thegamesdb.net) — requiere una API key pública propia.
// ------------------------------------------------------------------------------------------
class TheGamesDbClient : ScraperClient {
    override val name = "TheGamesDB"

    override fun scrape(game: Game, system: GameSystem, settings: AppSettings): ScrapeResult? {
        if (settings.tgdbApiKey.isBlank()) throw IOException("Falta la API key de TheGamesDB (Ajustes › Scraper)")
        val url = "https://api.thegamesdb.net/v1.1/Games/ByGameName".toHttpUrl().newBuilder().apply {
            addQueryParameter("apikey", settings.tgdbApiKey)
            addQueryParameter("name", game.name)
            addQueryParameter("fields", "players,publishers,genres,overview,rating")
            addQueryParameter("include", "boxart")
            if (system.theGamesDbId > 0) addQueryParameter("filter[platform]", system.theGamesDbId.toString())
        }.build().toString()
        val (code, body) = Http.get(url)
        if (code == 403 || code == 401) throw IOException("TheGamesDB rechazó la API key (HTTP $code)")
        if (code != 200) throw IOException("TheGamesDB HTTP $code")
        val root = Http.json.parseToJsonElement(body).jsonObject
        val games = root["data"].obj()?.get("games").arr()?.mapNotNull { it.obj() }.orEmpty()
        if (games.isEmpty()) return null
        val target = game.name.lowercase()
        val best = games.firstOrNull { it["game_title"].str()?.lowercase() == target } ?: games.first()
        val id = best["id"]?.jsonPrimitive?.contentOrNull ?: return null

        val boxBase = root["include"].obj()?.get("boxart").obj()?.get("base_url").obj()?.get("original").str()
        val boxes = root["include"].obj()?.get("boxart").obj()?.get("data").obj()?.get(id).arr()?.mapNotNull { it.obj() }.orEmpty()
        val media = HashMap<MediaType, String>()
        if (boxBase != null) {
            boxes.firstOrNull { it["side"].str() == "front" }?.get("filename").str()?.let { media[MediaType.BOX_FRONT] = boxBase + it }
            boxes.firstOrNull { it["side"].str() == "back" }?.get("filename").str()?.let { media[MediaType.BOX_BACK] = boxBase + it }
        }
        // Segunda llamada para capturas, fanart y logos.
        runCatching {
            val imgUrl = "https://api.thegamesdb.net/v1/Games/Images".toHttpUrl().newBuilder()
                .addQueryParameter("apikey", settings.tgdbApiKey)
                .addQueryParameter("games_id", id)
                .addQueryParameter("filter[type]", "screenshot,fanart,clearlogo,banner")
                .build().toString()
            val (c2, b2) = Http.get(imgUrl)
            if (c2 == 200) {
                val r2 = Http.json.parseToJsonElement(b2).jsonObject
                val base = r2["data"].obj()?.get("base_url").obj()?.get("original").str()
                val imgs = r2["data"].obj()?.get("images").obj()?.get(id).arr()?.mapNotNull { it.obj() }.orEmpty()
                if (base != null) {
                    fun first(t: String) = imgs.firstOrNull { it["type"].str() == t }?.get("filename").str()?.let { base + it }
                    first("screenshot")?.let { media[MediaType.SCREENSHOT] = it }
                    first("fanart")?.let { media[MediaType.FANART] = it }
                    first("clearlogo")?.let { media[MediaType.LOGO] = it }
                    first("banner")?.let { media[MediaType.MARQUEE] = it }
                }
            }
        }
        return ScrapeResult(
            name = best["game_title"].str(),
            description = best["overview"].str(),
            players = best["players"].str(),
            year = yearOf(best["release_date"].str()),
            media = media,
        )
    }
}

// ------------------------------------------------------------------------------------------
// SteamGridDB (https://www.steamgriddb.com) — carátulas, logos y fondos para apps Android.
// ------------------------------------------------------------------------------------------
class SteamGridDbClient : ScraperClient {
    override val name = "SteamGridDB"

    override fun scrape(game: Game, system: GameSystem, settings: AppSettings): ScrapeResult? {
        if (settings.sgdbApiKey.isBlank()) throw IOException("Falta la API key de SteamGridDB (Ajustes › Scraper)")
        val auth = mapOf("Authorization" to "Bearer ${settings.sgdbApiKey}")
        val term = java.net.URLEncoder.encode(game.name, "UTF-8").replace("+", "%20")
        val (code, body) = Http.get("https://www.steamgriddb.com/api/v2/search/autocomplete/$term", auth)
        if (code == 401) throw IOException("SteamGridDB rechazó la API key")
        if (code != 200) return null
        val id = Http.json.parseToJsonElement(body).jsonObject["data"].arr()?.firstOrNull()?.obj()?.get("id")?.jsonPrimitive?.contentOrNull
            ?: return null
        fun firstUrl(path: String): String? = runCatching {
            val (c, b) = Http.get("https://www.steamgriddb.com/api/v2/$path", auth)
            if (c != 200) null else Http.json.parseToJsonElement(b).jsonObject["data"].arr()?.firstOrNull()?.obj()?.get("url").str()
        }.getOrNull()
        val media = buildMap<MediaType, String> {
            firstUrl("grids/game/$id?dimensions=${settings.sgdbGridStyle}")?.let { put(MediaType.BOX_FRONT, it) }
            if (MediaType.LOGO in settings.scrapeMedia) firstUrl("logos/game/$id")?.let { put(MediaType.LOGO, it) }
            if (MediaType.FANART in settings.scrapeMedia || MediaType.SCREENSHOT in settings.scrapeMedia) {
                firstUrl("heroes/game/$id")?.let { put(MediaType.FANART, it); put(MediaType.SCREENSHOT, it) }
            }
        }
        return ScrapeResult(media = media)
    }
}

// ------------------------------------------------------------------------------------------
// IGDB (https://api-docs.igdb.com) — metadatos y carátulas; usa credenciales de Twitch.
// ------------------------------------------------------------------------------------------
class IgdbClient : ScraperClient {
    override val name = "IGDB"
    private var token: String? = null
    private var tokenExpiry = 0L

    private fun token(settings: AppSettings): String {
        token?.let { if (System.currentTimeMillis() < tokenExpiry) return it }
        val (code, body) = Http.postForm(
            "https://id.twitch.tv/oauth2/token",
            mapOf("client_id" to settings.igdbClientId, "client_secret" to settings.igdbClientSecret, "grant_type" to "client_credentials"),
        )
        if (code != 200) throw IOException("IGDB/Twitch rechazó las credenciales (HTTP $code)")
        val o = Http.json.parseToJsonElement(body).jsonObject
        val t = o["access_token"].str() ?: throw IOException("IGDB: respuesta sin token")
        token = t
        tokenExpiry = System.currentTimeMillis() + ((o["expires_in"].str()?.toLongOrNull() ?: 3600L) - 60) * 1000
        return t
    }

    override fun scrape(game: Game, system: GameSystem, settings: AppSettings): ScrapeResult? {
        if (settings.igdbClientId.isBlank() || settings.igdbClientSecret.isBlank()) {
            throw IOException("Faltan el Client ID / Secret de IGDB (Ajustes › Scraper)")
        }
        val safe = game.name.replace("\"", "")
        val query = "search \"$safe\"; fields name,summary,first_release_date,total_rating,genres.name," +
            "involved_companies.company.name,involved_companies.developer,involved_companies.publisher," +
            "cover.image_id,screenshots.image_id,artworks.image_id; limit 1;"
        val (code, body) = Http.post(
            "https://api.igdb.com/v4/games", query,
            mapOf("Client-ID" to settings.igdbClientId, "Authorization" to "Bearer ${token(settings)}", "Accept" to "application/json"),
        )
        if (code != 200) throw IOException("IGDB HTTP $code")
        val g = Http.json.parseToJsonElement(body).jsonArray.firstOrNull()?.obj() ?: return null
        fun img(id: String?, size: String) = id?.let { "https://images.igdb.com/igdb/image/upload/t_$size/$it.jpg" }
        val companies = g["involved_companies"].arr()?.mapNotNull { it.obj() }.orEmpty()
        fun company(role: String) = companies.firstOrNull { it[role].str() == "true" }?.get("company").obj()?.get("name").str()
        val year = g["first_release_date"].str()?.toLongOrNull()?.let { java.util.Calendar.getInstance().apply { timeInMillis = it * 1000 }.get(java.util.Calendar.YEAR) }
        val media = buildMap<MediaType, String> {
            img(g["cover"].obj()?.get("image_id").str(), "cover_big")?.let { put(MediaType.BOX_FRONT, it) }
            img(g["screenshots"].arr()?.firstOrNull()?.obj()?.get("image_id").str(), "screenshot_big")?.let { put(MediaType.SCREENSHOT, it) }
            img(g["artworks"].arr()?.firstOrNull()?.obj()?.get("image_id").str(), "1080p")?.let { put(MediaType.FANART, it) }
        }
        return ScrapeResult(
            name = g["name"].str(),
            description = g["summary"].str(),
            developer = company("developer"),
            publisher = company("publisher"),
            genre = g["genres"].arr()?.mapNotNull { it.obj()?.get("name").str() }?.take(3)?.joinToString(", "),
            year = year,
            rating = g["total_rating"].str()?.toFloatOrNull()?.let { it / 100f },
            media = media,
        )
    }
}
