package com.androemu.launcher.ui.screens

import android.view.KeyEvent as AKeyEvent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.nativeKeyCode
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.androemu.launcher.data.SystemEntry
import com.androemu.launcher.model.GameSystem
import com.androemu.launcher.model.SystemKind
import com.androemu.launcher.ui.components.ControllerArt
import com.androemu.launcher.ui.components.LocalSettings
import com.androemu.launcher.ui.components.UiSounds
import com.androemu.launcher.ui.theme.LocalLook
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

/** Imagen o sonido propio de una consola: primero el del tema, luego `<config>/media/systems/<id>.ext`. */
internal object SystemExtras {
    private val imageExt = listOf("png", "webp", "jpg")
    private val soundExt = listOf("ogg", "mp3", "wav")
    private fun find(configDir: String, id: String, exts: List<String>): File? =
        exts.asSequence().map { File(configDir, "media/systems/$id.$it") }.firstOrNull { it.isFile }

    fun image(configDir: String, id: String) = find(configDir, id, imageExt)
    fun consoleImage(configDir: String, id: String) = find(configDir, "$id-consola", imageExt)
    fun sound(configDir: String, id: String) = find(configDir, id, soundExt)
}

/** Distancia circular de [i] a la posición [pos] en una lista de [n] elementos, en (-n/2, n/2]. */
private fun circular(i: Int, pos: Float, n: Int): Float {
    var d = (i - pos) % n
    if (d > n / 2f) d -= n
    if (d <= -n / 2f) d += n
    return d
}

/**
 * Carrusel de mandos: la consola elegida en grande al centro con su nombre y año, y las vecinas
 * en pequeño a los lados sobre una línea. Gira en bucle con la cruceta, L/R o deslizando el dedo.
 */
@Composable
internal fun ControllerCarousel(
    entries: List<SystemEntry>,
    selected: Int,
    focusRequester: FocusRequester?,
    consoles: Boolean = false,
    onFocus: (Int) -> Unit,
    onOpen: (SystemEntry) -> Unit,
) {
    val s = LocalSettings.current
    val look = LocalLook.current
    val p = look.palette
    val pack = look.pack
    val n = entries.size
    val scope = rememberCoroutineScope()
    // Índice "virtual" sin límite para que la animación siga girando en la misma dirección al dar la vuelta.
    var virt by remember { mutableIntStateOf(selected) }
    val pos = remember { Animatable(selected.toFloat()) }
    val fr = focusRequester ?: remember { FocusRequester() }

    // Si L/R u otra pantalla cambian la selección, se sigue sin saltos.
    LaunchedEffect(selected, n) {
        if (n == 0) return@LaunchedEffect
        val cur = Math.floorMod(virt, n)
        if (cur != selected) {
            var step = selected - cur
            if (step > n / 2) step -= n
            if (step < -n / 2) step += n
            virt += step
        }
        pos.animateTo(virt.toFloat(), if (s.animations) spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow) else spring(stiffness = Spring.StiffnessHigh))
    }
    // Melodía de la consola cuando la selección se detiene un momento.
    LaunchedEffect(selected, n) {
        if (!s.consoleSounds || n == 0) return@LaunchedEffect
        delay(280)
        val sys = entries[selected.coerceIn(0, n - 1)].system
        val packSound = pack?.file(pack.pack.systems[sys.id]?.sound)
        UiSounds.console(sys, s.consoleSoundVolume, packSound ?: SystemExtras.sound(s.configDir, sys.id))
    }

    fun move(step: Int) {
        if (n == 0) return
        virt += step
        if (s.consoleSounds && !s.navSounds) UiSounds.nav(s.consoleSoundVolume / 2)
        onFocus(Math.floorMod(virt, n))
    }

    val extras = remember(entries, s.configDir, pack, consoles) {
        entries.associate { e ->
            val id = e.system.id
            id to if (consoles) (pack?.file(pack.pack.systems[id]?.console) ?: SystemExtras.consoleImage(s.configDir, id))
            else (pack?.file(pack.pack.systems[id]?.controller) ?: SystemExtras.image(s.configDir, id))
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .onKeyEvent { ev ->
                val code = ev.key.nativeKeyCode
                when {
                    code == AKeyEvent.KEYCODE_DPAD_LEFT && ev.type == KeyEventType.KeyDown -> { move(-1); true }
                    code == AKeyEvent.KEYCODE_DPAD_RIGHT && ev.type == KeyEventType.KeyDown -> { move(1); true }
                    (code == AKeyEvent.KEYCODE_DPAD_CENTER || code == AKeyEvent.KEYCODE_ENTER) -> {
                        if (ev.type == KeyEventType.KeyUp) entries.getOrNull(selected)?.let(onOpen)
                        true
                    }
                    else -> false
                }
            }
            .focusRequester(fr)
            .focusable()
            .pointerInput(n) {
                var acc = 0f
                detectHorizontalDragGestures(onDragEnd = { acc = 0f }) { ch, dx ->
                    ch.consume()
                    acc += dx
                    val stepPx = size.width * 0.09f
                    while (acc > stepPx) { move(-1); acc -= stepPx }
                    while (acc < -stepPx) { move(1); acc += stepPx }
                }
            }
            .pointerInput(n, selected) {
                detectTapGestures { o ->
                    val rel = (o.x - size.width / 2f) / size.width
                    when {
                        abs(rel) < 0.17f -> entries.getOrNull(selected)?.let(onOpen)
                        else -> {
                            // Toca una consola de los lados para ir directo a ella.
                            val a = abs(rel)
                            val dist = if (a < 0.285f) 1 else if (a < 0.395f) 2 else 3
                            move(if (rel < 0) -dist else dist)
                        }
                    }
                }
            },
    ) {
        val w = maxWidth
        val h = maxHeight
        val density = LocalDensity.current
        val wPx = with(density) { w.toPx() }
        val hPx = with(density) { h.toPx() }
        val bigW = minOf(w * 0.36f, h * 0.62f * 1.54f)
        val railY = h * 0.60f

        // Línea donde se apoyan las consolas, con hueco en el centro.
        Canvas(Modifier.fillMaxSize()) {
            val y = railY.toPx()
            val gap = bigW.toPx() * 0.62f
            val line = p.text.copy(alpha = 0.55f)
            drawLine(Brush.horizontalGradient(listOf(Color.Transparent, line), 0f, size.width / 2 - gap), Offset(0f, y), Offset(size.width / 2 - gap, y), 2.dp.toPx())
            drawLine(Brush.horizontalGradient(listOf(line, Color.Transparent), size.width / 2 + gap, size.width), Offset(size.width / 2 + gap, y), Offset(size.width, y), 2.dp.toPx())
        }

        if (n == 0) return@BoxWithConstraints
        val cur = pos.value
        // Se dibujan primero las lejanas para que la central quede encima.
        entries.indices.map { it to circular(it, cur, n) }
            .filter { abs(it.second) <= 3.6f }
            .sortedByDescending { abs(it.second) }
            .forEach { (i, d) ->
                val e = entries[i]
                val a = abs(d)
                val sign = if (d < 0) -1f else 1f
                val xFrac = if (a <= 1f) 0.235f * a else 0.235f + 0.112f * (a - 1f)
                val scale = if (a <= 1f) 1f - 0.7f * a else 0.3f
                val itemW = bigW * scale
                val itemH = itemW * 0.65f
                val cx = wPx / 2f + sign * xFrac * wPx
                val bottomY = with(density) { railY.toPx() } - with(density) { 6.dp.toPx() } * (1f - minOf(a, 1f))
                val alpha = (if (a > 3f) 1f - (a - 3f) / 0.6f else 1f).coerceIn(0f, 1f)
                val color = systemColor(e.system)
                Column(
                    Modifier
                        .offset { IntOffset((cx - with(density) { itemW.toPx() } / 2f).roundToInt(), (bottomY - with(density) { itemH.toPx() }).roundToInt()) }
                        .width(itemW)
                        .alpha(alpha),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SystemArt(e.system, color, extras[e.system.id], consoles, Modifier.width(itemW).height(itemH))
                }
                if (a > 0.5f) {
                    // Nombre pequeño debajo de las vecinas.
                    Text(
                        e.system.shortName, color = p.text.copy(alpha = 0.85f * alpha), fontWeight = FontWeight.Bold,
                        fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                        modifier = Modifier
                            .offset { IntOffset((cx - with(density) { 50.dp.toPx() }).roundToInt(), (bottomY - hPx * 0.0f + with(density) { 6.dp.toPx() }).roundToInt()) }
                            .width(100.dp),
                    )
                }
            }

        // Nombre y año de la consola elegida.
        val e = entries[Math.floorMod(cur.roundToInt(), n)]
        Column(
            Modifier.fillMaxWidth().offset(y = railY + 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val logo = pack?.file(pack.pack.systems[e.system.id]?.logo)
            if (logo != null) {
                AsyncImage(model = logo, contentDescription = e.system.name, contentScale = ContentScale.Fit, modifier = Modifier.width(bigW * 0.8f).height(h * 0.13f))
            } else {
                Text(
                    e.system.name, color = p.text, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(w * 0.5f),
                )
            }
            val meta = listOfNotNull(
                e.system.year.takeIf { it > 0 }?.toString(),
                if (s.showGameCount) "${e.count} ${if (e.system.kind == SystemKind.ANDROID_APPS) "apps" else "juegos"}" else null,
            ).joinToString("  ·  ")
            if (meta.isNotBlank()) Text(meta, color = p.textDim, style = MaterialTheme.typography.titleSmall)
        }
    }
    LaunchedEffect(Unit) { runCatching { fr.requestFocus() } }
}

@Composable
private fun SystemArt(system: GameSystem, color: Color, custom: File?, consoles: Boolean, modifier: Modifier) {
    if (custom != null) AsyncImage(model = custom, contentDescription = system.name, contentScale = ContentScale.Fit, modifier = modifier)
    else if (consoles) com.androemu.launcher.ui.components.ConsoleArt(system, color, modifier)
    else ControllerArt(system, color, modifier)
}
