package com.androemu.launcher.ui.components

import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.androemu.launcher.AndroEmuApp
import com.androemu.launcher.data.AppSettings
import com.androemu.launcher.data.BackgroundStyle
import com.androemu.launcher.model.Game
import com.androemu.launcher.model.MediaType
import com.androemu.launcher.ui.theme.LocalLook
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val LocalApp = staticCompositionLocalOf<AndroEmuApp> { error("App no disponible") }
val LocalSettings = staticCompositionLocalOf { AppSettings() }

/** Fondo de pantalla según el estilo elegido en Ajustes › Interfaz. */
@Composable
fun ScreenBackground(accent: Color? = null, fanart: String? = null, systemBackground: File? = null, content: @Composable BoxScope.() -> Unit) {
    val s = LocalSettings.current
    val p = LocalLook.current.palette
    val packBg = LocalLook.current.pack?.file(LocalLook.current.pack?.pack?.backgroundImage)
    Box(Modifier.fillMaxSize().background(p.background)) {
        when {
            systemBackground != null -> FullImage(systemBackground.absolutePath, s.backgroundDim, p.background)
            s.backgroundStyle == BackgroundStyle.IMAGE && s.backgroundImage.isNotBlank() -> FullImage(s.backgroundImage, s.backgroundDim, p.background)
            s.backgroundStyle == BackgroundStyle.FANART && fanart != null -> FullImage(fanart, s.backgroundDim, p.background)
            packBg != null -> FullImage(packBg.absolutePath, s.backgroundDim, p.background)
            s.backgroundStyle == BackgroundStyle.SOLID -> Unit
            s.backgroundStyle == BackgroundStyle.SYSTEM_COLOR && accent != null -> Box(
                Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.45f), p.background)))
            )
            else -> Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(listOf(p.background2, p.background, (accent ?: p.primary).copy(alpha = 0.18f)))
                )
            )
        }
        content()
    }
}

@Composable
private fun FullImage(path: String, dim: Float, bg: Color) {
    AsyncImage(model = File(path), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    Box(Modifier.fillMaxSize().background(bg.copy(alpha = dim)))
}

@Composable
fun Clock() {
    val s = LocalSettings.current
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(15_000) } }
    val fmt = remember(s.clock24h) { SimpleDateFormat(if (s.clock24h) "HH:mm" else "h:mm a", Locale.getDefault()) }
    Text(fmt.format(now), style = MaterialTheme.typography.titleMedium, color = LocalLook.current.palette.text)
}

@Composable
fun Battery() {
    val context = LocalContext.current
    var level by remember { mutableIntStateOf(-1) }
    var charging by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            val i: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (i != null) {
                val l = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val sc = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
                level = if (l >= 0) l * 100 / sc else -1
                val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
            }
            delay(60_000)
        }
    }
    if (level < 0) return
    val p = LocalLook.current.palette
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(if (charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryFull, null, tint = if (level < 20 && !charging) Color(0xFFFF5252) else p.text, modifier = Modifier.size(18.dp))
        Text("$level%", style = MaterialTheme.typography.labelLarge, color = p.text)
    }
}

@Composable
fun StatusCluster() {
    val s = LocalSettings.current
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (s.showBattery) Battery()
        if (s.showClock) Clock()
    }
}

/** Contenedor enfocable con resaltado: escala, borde y brillo cuando tiene el foco (D-pad / mando). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FocusCard(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onFocus: (() -> Unit)? = null,
    focusRequester: FocusRequester? = null,
    shapeRadius: Int = LocalLook.current.corner,
    background: Color = LocalLook.current.palette.surface,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    val s = LocalSettings.current
    val p = LocalLook.current.palette
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused && s.animations) s.focusScale else 1f, label = "focusScale")
    val shape = RoundedCornerShape(shapeRadius.dp)
    Box(
        modifier
            .scale(scale)
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { st ->
                if (st.isFocused && !focused) onFocus?.invoke()
                focused = st.isFocused
            }
            .clip(shape)
            .background(if (focused) p.surfaceHigh else background)
            .border(if (focused) 3.dp else 0.dp, if (focused) p.focus else Color.Transparent, shape)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
    ) { content(focused) }
}

/** Imagen de un juego (o icono de la app Android) con alternativa si no hay medios. */
@Composable
fun GameArt(game: Game, type: MediaType, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop, fallbackColor: Color? = null) {
    val app = LocalApp.current
    val s = LocalSettings.current
    val p = LocalLook.current.palette
    val path = game.media[type] ?: if (type == MediaType.BOX_FRONT) game.media[MediaType.SCREENSHOT] else null
    Box(modifier.background(fallbackColor?.copy(alpha = 0.35f) ?: p.surfaceHigh), contentAlignment = Alignment.Center) {
        when {
            path != null && File(path).exists() ->
                AsyncImage(model = File(path), contentDescription = game.name, contentScale = contentScale, modifier = Modifier.fillMaxSize())
            game.isAndroidApp && s.useAppIconAsFallback -> {
                val bmp = remember(game.packageName) { app.apps.icon(game.packageName!!) }
                if (bmp != null) Image(bmp.asImageBitmap(), game.name, Modifier.fillMaxSize(0.6f), contentScale = ContentScale.Fit)
            }
            else -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(8.dp)) {
                Icon(Icons.Filled.SportsEsports, null, tint = p.textDim, modifier = Modifier.size(32.dp))
                Text(game.name, color = p.text, style = MaterialTheme.typography.labelLarge, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        if (s.showFavoriteBadge && game.favorite) {
            Icon(Icons.Filled.Star, null, tint = Color(0xFFFFC107), modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(20.dp))
        }
    }
}

@Composable
fun RatingStars(rating: Float) {
    if (rating <= 0f) return
    val p = LocalLook.current.palette
    Row {
        val full = (rating * 5f + 0.25f).toInt().coerceIn(0, 5)
        repeat(5) { i -> Icon(Icons.Filled.Star, null, tint = if (i < full) Color(0xFFFFC107) else p.textDim.copy(alpha = 0.3f), modifier = Modifier.size(16.dp)) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MarqueeText(text: String, style: androidx.compose.ui.text.TextStyle, color: Color, active: Boolean, modifier: Modifier = Modifier, weight: FontWeight? = null) {
    val s = LocalSettings.current
    Text(
        text, style = style, color = color, maxLines = 1, fontWeight = weight,
        overflow = if (active && s.marqueeLongTitles) TextOverflow.Clip else TextOverflow.Ellipsis,
        modifier = if (active && s.marqueeLongTitles && s.animations) modifier.basicMarquee() else modifier,
    )
}

/** Barra inferior de ayuda con los botones disponibles. */
@Composable
fun HelpBar(items: List<Pair<String, String>>, modifier: Modifier = Modifier) {
    if (!LocalSettings.current.showHelpBar) return
    val p = LocalLook.current.palette
    Row(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        items.forEach { (btn, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(RoundedCornerShape(6.dp)).background(p.surfaceHigh).padding(horizontal = 6.dp, vertical = 2.dp)) {
                    Text(btn, style = MaterialTheme.typography.labelMedium, color = p.text, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, color = p.textDim)
            }
        }
    }
}

data class MenuEntry(
    val label: String,
    val detail: String? = null,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * Menú superpuesto dentro de la misma ventana (no usa Dialog), para que el mapeo de
 * botones del mando siga funcionando. El foco queda atrapado dentro del menú.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun OverlayMenu(title: String, entries: List<MenuEntry>, onDismiss: () -> Unit, subtitle: String? = null) {
    val p = LocalLook.current.palette
    val corner = LocalLook.current.corner
    val first = remember { FocusRequester() }
    BackHandler(onBack = onDismiss)
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f))
            .tapNoFocus(onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth(0.9f).heightIn(max = 640.dp)
                .clip(RoundedCornerShape(corner.dp)).background(p.surface)
                .tapNoFocus { }
                .padding(16.dp)
                .focusProperties { exit = { FocusRequester.Cancel } }
                .focusGroup(),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = p.text, fontWeight = FontWeight.Bold)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = p.textDim)
            Spacer(Modifier.size(10.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(entries) { i, e ->
                    FocusCard(
                        Modifier.fillMaxWidth(),
                        onClick = { if (e.enabled) e.onClick() },
                        focusRequester = if (i == 0) first else null,
                        shapeRadius = (corner * 0.7f).toInt(),
                        background = p.surface,
                    ) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (e.icon != null) {
                                Icon(e.icon, null, tint = if (e.enabled) p.primary else p.textDim, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.width(12.dp))
                            }
                            Text(e.label, color = if (e.enabled) p.text else p.textDim, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            if (e.detail != null) Text(e.detail, color = p.secondary, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(entries.size) { runCatching { first.requestFocus() } }
}

/** Detecta toques sin volver el elemento enfocable (para el fondo de los menús). */
fun Modifier.tapNoFocus(onTap: () -> Unit): Modifier = this.pointerInput(onTap) { detectTapGestures { onTap() } }
