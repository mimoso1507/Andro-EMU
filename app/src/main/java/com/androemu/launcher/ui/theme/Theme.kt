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
import com.androemu.launcher.data.AppJson
import com.androemu.launcher.data.AppSettings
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
) {
    @Serializable
    data class SystemTheme(val color: String? = null, val logo: String? = null, val background: String? = null)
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
)

val LocalLook = staticCompositionLocalOf { UiLook(Palettes.all.first(), null, 14, 1f) }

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
    val base = Typography()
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
