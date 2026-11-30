package com.androemu.launcher.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontFamily
import com.androemu.launcher.data.AppJson
import com.androemu.launcher.data.AppSettings
import com.androemu.launcher.data.BackgroundStyle
import com.androemu.launcher.data.CoverAspect
import com.androemu.launcher.data.GameViewStyle
import com.androemu.launcher.data.ListDensity
import com.androemu.launcher.data.SystemViewStyle
import com.androemu.launcher.data.TransitionStyle
import com.androemu.launcher.data.UiFont
import kotlinx.serialization.Serializable
import java.io.File

/** Paleta completa del front end. Todas las pantallas leen colores de aquí. */
@Immutable
data class Palette(
    val id: String,
    val name: String,
    val background: Color,
    val background2: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val primary: Color,
    val secondary: Color,
    val text: Color,
    val textDim: Color,
    val focus: Color,
    val isLight: Boolean = false,
)

private fun c(hex: String): Color = parseColor(hex) ?: Color.Magenta

fun parseColor(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    val h = hex.removePrefix("#")
    val v = h.toLongOrNull(16) ?: return null
    return when (h.length) {
        6 -> Color(0xFF000000 or v)
        8 -> Color(v)
        else -> null
    }
}

object Palettes {
    val all = listOf(
        Palette("neon", "Neón nocturno", c("#0E1020"), c("#1B1440"), c("#1A1C33"), c("#262949"), c("#7C5CFF"), c("#2EE6C5"), c("#F2F3FF"), c("#9AA0C3"), c("#FFFFFF")),
        Palette("midnight", "Medianoche", c("#0B0F17"), c("#121A2A"), c("#151C2B"), c("#1F2940"), c("#4C8DFF"), c("#FFB547"), c("#EAF0FF"), c("#8A96B3"), c("#BFD6FF")),
        Palette("arcade", "Arcade de barrio", c("#170C08"), c("#2E1209"), c("#24140D"), c("#361D12"), c("#FF7A1A"), c("#FFD23F"), c("#FFF4E6"), c("#C7A58E"), c("#FFE1C2")),
        Palette("forest", "Bosque", c("#0B1410"), c("#10261C"), c("#13211A"), c("#1C3226"), c("#3DDC84"), c("#C6F36B"), c("#EBFFF3"), c("#8DB3A0"), c("#D6FFE8")),
        Palette("sakura", "Sakura", c("#1A0E15"), c("#2D1324"), c("#26151F"), c("#3A1F30"), c("#FF6FA8"), c("#FFD1E3"), c("#FFF0F6"), c("#C79AB0"), c("#FFE3EF")),
        Palette("ocean", "Océano", c("#06141C"), c("#0A2633"), c("#0D2029"), c("#14303D"), c("#1EC8E8"), c("#7CF0C9"), c("#E8FBFF"), c("#86AFBD"), c("#CFF7FF")),
        Palette("mono", "Monocromo", c("#0D0D0D"), c("#1A1A1A"), c("#181818"), c("#262626"), c("#FFFFFF"), c("#BDBDBD"), c("#FFFFFF"), c("#9E9E9E"), c("#FFFFFF")),
        Palette("contrast", "Alto contraste", c("#000000"), c("#000000"), c("#000000"), c("#1A1A1A"), c("#FFE600"), c("#00E5FF"), c("#FFFFFF"), c("#E0E0E0"), c("#FFE600")),
        Palette("paper", "Papel (claro)", c("#F4F1EA"), c("#E7E1D3"), c("#FFFFFF"), c("#ECE6DA"), c("#3D5AFE"), c("#E65100"), c("#1E1E24"), c("#6B6B76"), c("#1E1E24"), isLight = true),
        Palette("candy", "Caramelo (claro)", c("#FFF5FB"), c("#FBE3F1"), c("#FFFFFF"), c("#F8E8F2"), c("#D6337F"), c("#2D9CDB"), c("#2A1A24"), c("#7E6474"), c("#2A1A24"), isLight = true),
    )

    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all.first()
}

/**
 * Paquete de tema externo: carpeta `<config>/themes/<nombre>/theme.json`.
 * Permite colores propios, fondo, y por sistema: color, logo y fondo.
 */
@Serializable
data class ThemePack(
    val name: String = "",
    val base: String = "neon",
    val colors: Map<String, String> = emptyMap(),
    val backgroundImage: String? = null,
    val fontScale: Float? = null,
    val cornerRadius: Int? = null,
    val systems: Map<String, SystemTheme> = emptyMap(),
    /** Distribución completa (vistas, tamaños, letra). Si está, se aplica al elegir el tema. */
    val layout: ThemeLayout? = null,
) {
    @Serializable
    data class SystemTheme(
        val color: String? = null, val logo: String? = null, val background: String? = null,
        /** Imagen del mando/consola para el carrusel de mandos (png con transparencia). */
        val controller: String? = null,
        /** Imagen de la consola para el carrusel de consolas. */
        val console: String? = null,
        /** Sonido al elegir la consola (ogg, mp3 o wav). */
        val sound: String? = null,
    )
}

data class LoadedTheme(val dir: File, val pack: ThemePack) {
    fun file(rel: String?): File? = rel?.let { File(dir, it) }?.takeIf { it.isFile }
}

class ThemeRepository {
    fun available(settings: AppSettings): List<LoadedTheme> {
        val root = File(settings.configDir, "themes")
        return root.listFiles()?.filter { it.isDirectory }?.mapNotNull { d ->
            val f = File(d, "theme.json")
            if (!f.isFile) null else runCatching {
                LoadedTheme(d, AppJson.decodeFromString(ThemePack.serializer(), f.readText()).let { if (it.name.isBlank()) it.copy(name = d.name) else it })
            }.getOrNull()
        }.orEmpty()
    }

    private fun slug(name: String) = name.trim().lowercase()
        .replace(Regex("[áàä]"), "a").replace(Regex("[éèë]"), "e").replace(Regex("[íìï]"), "i")
        .replace(Regex("[óòö]"), "o").replace(Regex("[úùü]"), "u").replace("ñ", "n")
        .replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "tema" }

    /** Guarda el aspecto actual como tema en `<config>/themes/<nombre>/theme.json`. */
    fun saveCurrent(settings: AppSettings, name: String): File {
        val dir = File(settings.configDir, "themes/${slug(name)}").apply { mkdirs() }
        val layout = ThemeLayout.from(settings)
        val pack = ThemePack(name = name, base = layout.palette, colors = layout.colors, layout = layout)
        File(dir, "theme.json").writeText(AppJson.encodeToString(ThemePack.serializer(), pack))
        return dir
    }

    /** Crea un .zip del tema (carpeta completa, con imágenes si las tiene) en Descargas. */
    fun exportZip(settings: AppSettings, name: String): File {
        val dir = saveCurrent(settings, name)
        val out = File("/storage/emulated/0/Download/Andro-EMU-tema-${dir.name}.zip")
        out.parentFile?.mkdirs()
        java.util.zip.ZipOutputStream(out.outputStream()).use { zos ->
            dir.walkTopDown().filter { it.isFile }.forEach { f ->
                zos.putNextEntry(java.util.zip.ZipEntry("${dir.name}/" + f.relativeTo(dir).path.replace('\\', '/')))
                f.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
        return out
    }

    /** Importa un tema desde un .zip (carpeta con theme.json) o un theme.json suelto. Devuelve el nombre de carpeta. */
    fun import(settings: AppSettings, bytes: ByteArray, fileName: String): String {
        val root = File(settings.configDir, "themes").apply { mkdirs() }
        val isZip = bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
        if (!isZip) {
            val pack = AppJson.decodeFromString(ThemePack.serializer(), bytes.decodeToString())
            val name = pack.name.ifBlank { fileName.substringBeforeLast('.') }
            val dir = File(root, slug(name)).apply { mkdirs() }
            File(dir, "theme.json").writeBytes(bytes)
            return dir.name
        }
        val target = File(root, slug(fileName.substringBeforeLast('.').removePrefix("Andro-EMU-tema-"))).apply { mkdirs() }
        val canonical = target.canonicalPath + File.separator
        var stripPrefix: String? = null
        java.util.zip.ZipInputStream(bytes.inputStream()).use { zis ->
            generateSequence { zis.nextEntry }.forEach { e ->
                var rel = e.name.replace('\\', '/')
                if (stripPrefix == null) stripPrefix = if (rel.contains('/') && !rel.startsWith("theme.json")) rel.substringBefore('/') + "/" else ""
                stripPrefix?.let { if (it.isNotEmpty() && rel.startsWith(it)) rel = rel.removePrefix(it) }
                if (rel.isBlank() || e.isDirectory) return@forEach
                val f = File(target, rel)
                if (!f.canonicalPath.startsWith(canonical)) return@forEach
                f.parentFile?.mkdirs()
                f.outputStream().use { zis.copyTo(it) }
            }
        }
        require(File(target, "theme.json").isFile) { "El .zip no contiene theme.json" }
        return target.name
    }

    fun load(settings: AppSettings): LoadedTheme? =
        if (settings.themePack.isBlank()) null else available(settings).firstOrNull { it.dir.name == settings.themePack }

    fun palette(settings: AppSettings, pack: LoadedTheme?): Palette {
        var p = Palettes.byId(pack?.pack?.base ?: settings.themeId)
        pack?.pack?.colors?.let { m ->
            p = p.copy(
                background = parseColor(m["background"]) ?: p.background,
                background2 = parseColor(m["background2"]) ?: p.background2,
                surface = parseColor(m["surface"]) ?: p.surface,
                surfaceHigh = parseColor(m["surfaceHigh"]) ?: p.surfaceHigh,
                primary = parseColor(m["primary"]) ?: p.primary,
                secondary = parseColor(m["secondary"]) ?: p.secondary,
                text = parseColor(m["text"]) ?: p.text,
                textDim = parseColor(m["textDim"]) ?: p.textDim,
                focus = parseColor(m["focus"]) ?: p.focus,
            )
        }
        val m = settings.customColors
        if (m.isNotEmpty()) p = p.copy(
            background = parseColor(m["background"]) ?: p.background,
            background2 = parseColor(m["background2"]) ?: p.background2,
            surface = parseColor(m["surface"]) ?: p.surface,
            surfaceHigh = parseColor(m["surfaceHigh"]) ?: p.surfaceHigh,
            primary = parseColor(m["primary"]) ?: p.primary,
            secondary = parseColor(m["secondary"]) ?: p.secondary,
            text = parseColor(m["text"]) ?: p.text,
            textDim = parseColor(m["textDim"]) ?: p.textDim,
            focus = parseColor(m["focus"]) ?: p.focus,
        )
        parseColor(settings.accentOverride)?.let { p = p.copy(primary = it) }
        return p
    }
}

@Immutable
data class UiLook(
    val palette: Palette,
    val pack: LoadedTheme?,
    val corner: Int,
    val fontScale: Float,
    val font: FontFamily = FontFamily.Default,
    /** Alto del carrusel horizontal de carátulas / ancho del vertical (dp). */
    val carouselSize: Int = 320,
    /** Fracción del ancho para la lista en la vista con detalles. */
    val listWidth: Float = 0.46f,
    /** Fracción del alto del panel de detalle para imagen/vídeo. */
    val mediaSize: Float = 0.55f,
)

val LocalLook = staticCompositionLocalOf { UiLook(Palettes.all.first(), null, 14, 1f) }

fun UiFont.family(): FontFamily = when (this) {
    UiFont.DEFAULT -> FontFamily.Default
    UiFont.SANS -> FontFamily.SansSerif
    UiFont.SERIF -> FontFamily.Serif
    UiFont.MONO -> FontFamily.Monospace
    UiFont.CURSIVE -> FontFamily.Cursive
}

/** Todo lo que define un tema completo. Se guarda/exporta dentro de theme.json. */
@Serializable
data class ThemeLayout(
    val palette: String = "neon",
    val colors: Map<String, String> = emptyMap(),
    val font: UiFont = UiFont.DEFAULT,
    val fontScale: Float = 1f,
    val cornerRadius: Int = 14,
    val systemView: SystemViewStyle = SystemViewStyle.CAROUSEL,
    val gameView: GameViewStyle = GameViewStyle.DETAILED,
    val gridColumns: Int = 5,
    val coverAspect: CoverAspect = CoverAspect.BOX,
    val listDensity: ListDensity = ListDensity.NORMAL,
    val background: BackgroundStyle = BackgroundStyle.GRADIENT,
    val backgroundDim: Float = 0.55f,
    val focusScale: Float = 1.08f,
    val carouselSize: Int = 320,
    val listWidth: Float = 0.46f,
    val mediaSize: Float = 0.55f,
    val showVideo: Boolean = true,
    val transition: TransitionStyle = TransitionStyle.SLIDE,
) {
    fun applyTo(s: AppSettings, name: String): AppSettings = s.copy(
        themeId = palette, customColors = colors, uiFont = font, fontScale = fontScale, cornerRadius = cornerRadius,
        systemViewStyle = systemView, gameViewStyle = gameView, gridColumns = gridColumns, coverAspect = coverAspect,
        listDensity = listDensity, backgroundStyle = background, backgroundDim = backgroundDim, focusScale = focusScale,
        carouselSize = carouselSize, listWidth = listWidth, mediaSize = mediaSize, showVideoInDetail = showVideo,
        transitionStyle = transition, accentOverride = "", themeName = name,
    )

    companion object {
        fun from(s: AppSettings) = ThemeLayout(
            s.themeId, s.customColors, s.uiFont, s.fontScale, s.cornerRadius, s.systemViewStyle, s.gameViewStyle, s.gridColumns,
            s.coverAspect, s.listDensity, s.backgroundStyle, s.backgroundDim, s.focusScale, s.carouselSize, s.listWidth,
            s.mediaSize, s.showVideoInDetail, s.transitionStyle,
        )
    }
}

/** Los 12 temas de serie. Cada uno cambia colores, distribución de la lista de juegos, tamaños y letra. */
object BuiltInThemes {
    val all: List<Pair<String, ThemeLayout>> = listOf(
        "Neón nocturno" to ThemeLayout("neon"),
        "Medianoche" to ThemeLayout("midnight", gameView = GameViewStyle.GRID, gridColumns = 6, font = UiFont.SANS, cornerRadius = 10, systemView = SystemViewStyle.GRID),
        "Arcade de barrio" to ThemeLayout("arcade", gameView = GameViewStyle.BIG_COVER, font = UiFont.MONO, cornerRadius = 4, carouselSize = 360, focusScale = 1.12f, transition = TransitionStyle.SCALE),
        "Bosque" to ThemeLayout("forest", gameView = GameViewStyle.CAROUSEL_V, font = UiFont.SERIF, cornerRadius = 18, systemView = SystemViewStyle.VERTICAL, mediaSize = 0.6f),
        "Sakura" to ThemeLayout("sakura", gameView = GameViewStyle.GRID, gridColumns = 5, cornerRadius = 26, fontScale = 1.05f, transition = TransitionStyle.FADE),
        "Océano" to ThemeLayout("ocean", gameView = GameViewStyle.DETAILED, listWidth = 0.36f, mediaSize = 0.68f, background = BackgroundStyle.FANART, backgroundDim = 0.7f),
        "Monocromo" to ThemeLayout("mono", gameView = GameViewStyle.COMPACT, font = UiFont.MONO, cornerRadius = 0, listDensity = ListDensity.COMPACT, systemView = SystemViewStyle.LIST, transition = TransitionStyle.NONE),
        "Alto contraste" to ThemeLayout("contrast", gameView = GameViewStyle.DETAILED, fontScale = 1.25f, focusScale = 1.12f, listDensity = ListDensity.LARGE, background = BackgroundStyle.SOLID),
        "Papel" to ThemeLayout("paper", gameView = GameViewStyle.GRID, gridColumns = 4, font = UiFont.SERIF, cornerRadius = 6, background = BackgroundStyle.SOLID),
        "Caramelo" to ThemeLayout("candy", gameView = GameViewStyle.BIG_COVER, cornerRadius = 28, carouselSize = 300, font = UiFont.SANS, transition = TransitionStyle.SCALE),
        "Mandos clásicos" to ThemeLayout("midnight", colors = mapOf("background" to "#3A3A3D", "background2" to "#2E2E31", "surface" to "#444448", "surfaceHigh" to "#55555A", "text" to "#F2F2F4", "textDim" to "#B4B4BA", "primary" to "#E6E6EA", "focus" to "#FFFFFF"), font = UiFont.SANS, systemView = SystemViewStyle.CONTROLLERS, background = BackgroundStyle.SOLID, gameView = GameViewStyle.BIG_COVER, transition = TransitionStyle.SLIDE),
        "Consolas clásicas" to ThemeLayout("midnight", colors = mapOf("background" to "#3A3A3D", "background2" to "#2E2E31", "surface" to "#444448", "surfaceHigh" to "#55555A", "text" to "#F2F2F4", "textDim" to "#B4B4BA", "primary" to "#E6E6EA", "focus" to "#FFFFFF"), font = UiFont.SANS, systemView = SystemViewStyle.CONSOLES, background = BackgroundStyle.SOLID, gameView = GameViewStyle.BIG_COVER, transition = TransitionStyle.SLIDE),
    )
}

@Composable
fun AndroEmuTheme(look: UiLook, content: @Composable () -> Unit) {
    val p = look.palette
    val scheme = if (p.isLight) lightColorScheme(
        primary = p.primary, secondary = p.secondary, background = p.background, surface = p.surface,
        onBackground = p.text, onSurface = p.text, surfaceVariant = p.surfaceHigh, onSurfaceVariant = p.textDim,
    ) else darkColorScheme(
        primary = p.primary, secondary = p.secondary, background = p.background, surface = p.surface,
        onBackground = p.text, onSurface = p.text, surfaceVariant = p.surfaceHigh, onSurfaceVariant = p.textDim,
    )
    val base = Typography().let { t ->
        val f = look.font
        fun TextStyle.ff() = copy(fontFamily = f)
        Typography(
            displayLarge = t.displayLarge.ff(), displayMedium = t.displayMedium.ff(), displaySmall = t.displaySmall.ff(),
            headlineLarge = t.headlineLarge.ff(), headlineMedium = t.headlineMedium.ff(), headlineSmall = t.headlineSmall.ff(),
            titleLarge = t.titleLarge.ff(), titleMedium = t.titleMedium.ff(), titleSmall = t.titleSmall.ff(),
            bodyLarge = t.bodyLarge.ff(), bodyMedium = t.bodyMedium.ff(), bodySmall = t.bodySmall.ff(),
            labelLarge = t.labelLarge.ff(), labelMedium = t.labelMedium.ff(), labelSmall = t.labelSmall.ff(),
        )
    }
    fun TextStyle.scaled(): TextStyle = copy(fontSize = fontSize.times(look.fontScale), lineHeight = if (lineHeight == TextUnit.Unspecified) lineHeight else lineHeight.times(look.fontScale))
    val typo = Typography(
        displayLarge = base.displayLarge.scaled(), displayMedium = base.displayMedium.scaled(), displaySmall = base.displaySmall.scaled(),
        headlineLarge = base.headlineLarge.scaled(), headlineMedium = base.headlineMedium.scaled(), headlineSmall = base.headlineSmall.scaled(),
        titleLarge = base.titleLarge.scaled(), titleMedium = base.titleMedium.scaled(), titleSmall = base.titleSmall.scaled(),
        bodyLarge = base.bodyLarge.scaled(), bodyMedium = base.bodyMedium.scaled(), bodySmall = base.bodySmall.scaled(),
        labelLarge = base.labelLarge.scaled(), labelMedium = base.labelMedium.scaled(), labelSmall = base.labelSmall.copy(fontSize = 11.sp).scaled(),
    )
    MaterialTheme(colorScheme = scheme, typography = typo, content = content)
}
