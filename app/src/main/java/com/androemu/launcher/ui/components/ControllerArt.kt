package com.androemu.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.androemu.launcher.model.GameSystem
import com.androemu.launcher.model.SystemKind

/**
 * Ilustraciones originales de mandos y consolas, dibujadas con formas simples (sin imágenes ni logos de terceros).
 * Todas se dibujan en un lienzo virtual de 200 × 130 que se escala al tamaño disponible.
 */
enum class ArtShape { PAD_RECT, PAD_DOGBONE, PAD_CRESCENT, PAD_DUAL, PAD_TRIDENT, REMOTE, HANDHELD_V, HANDHELD_H, CLAMSHELL, ARCADE, JOYSTICK, KEYBOARD, STAR }

/** Colores de cada ilustración. */
data class ArtStyle(
    val shape: ArtShape,
    val body: Color,
    val face: Color = body,
    val buttons: List<Color> = listOf(Color(0xFF3A3A40)),
    val dark: Color = Color(0xFF26262B),
    val screen: Color = Color(0xFF8FA3B8),
    val sticks: Int = 0,
    val buttonCount: Int = 4,
)

private val GRAY = Color(0xFFD5D5DA)
private val LIGHT = Color(0xFFEDEDF0)
private val BLACK = Color(0xFF2A2A2F)
private val RED = Color(0xFFD83A3A)
private val BLUE = Color(0xFF3D6FD8)
private val GREEN = Color(0xFF3BAA5C)
private val YELLOW = Color(0xFFF2C230)
private val PURPLE = Color(0xFF6C4FB8)
private val FOUR = listOf(GREEN, RED, BLUE, YELLOW)

object ControllerArts {
    fun styleFor(system: GameSystem, accent: Color): ArtStyle = when (system.id) {
        "nes" -> ArtStyle(ArtShape.PAD_RECT, GRAY, BLACK, listOf(RED, RED), buttonCount = 2)
        "mastersystem" -> ArtStyle(ArtShape.PAD_RECT, BLACK, Color(0xFF3B3B42), listOf(LIGHT, LIGHT), buttonCount = 2)
        "pcengine" -> ArtStyle(ArtShape.PAD_RECT, LIGHT, Color(0xFF4A4A52), listOf(BLACK, BLACK), buttonCount = 2)
        "snes" -> ArtStyle(ArtShape.PAD_DOGBONE, GRAY, GRAY, listOf(GREEN, BLUE, RED, YELLOW))
        "megadrive", "segacd", "sega32x" -> ArtStyle(ArtShape.PAD_CRESCENT, BLACK, BLACK, listOf(Color(0xFF6B6B74)), buttonCount = 6)
        "saturn" -> ArtStyle(ArtShape.PAD_CRESCENT, Color(0xFF3E3E46), Color(0xFF3E3E46), listOf(BLUE, GREEN, RED, YELLOW, PURPLE, Color(0xFF9AA0A6)), buttonCount = 6)
        "n64" -> ArtStyle(ArtShape.PAD_TRIDENT, GRAY, GRAY, listOf(BLUE, GREEN, YELLOW, RED))
        "psx" -> ArtStyle(ArtShape.PAD_DUAL, GRAY, GRAY, listOf(GREEN, RED, Color(0xFFE07BB5), BLUE), sticks = 2)
        "ps2" -> ArtStyle(ArtShape.PAD_DUAL, BLACK, BLACK, listOf(GREEN, RED, Color(0xFFE07BB5), BLUE), sticks = 2)
        "ps3" -> ArtStyle(ArtShape.PAD_DUAL, Color(0xFF1E1E22), Color(0xFF1E1E22), listOf(GREEN, RED, Color(0xFFE07BB5), BLUE), sticks = 2)
        "dreamcast" -> ArtStyle(ArtShape.PAD_DUAL, LIGHT, LIGHT, listOf(YELLOW, RED, BLUE, GREEN), sticks = 1)
        "gc" -> ArtStyle(ArtShape.PAD_DUAL, Color(0xFF5B4A9C), Color(0xFF5B4A9C), listOf(GREEN, RED, LIGHT, LIGHT), sticks = 2)
        "switch" -> ArtStyle(ArtShape.PAD_DUAL, BLACK, Color(0xFF3A3A40), listOf(Color(0xFF00BCD4), Color(0xFFFF5252)), sticks = 2)
        "windows", "ports" -> ArtStyle(ArtShape.PAD_DUAL, BLACK, BLACK, listOf(GREEN, RED, BLUE, YELLOW), sticks = 2)
        "wii" -> ArtStyle(ArtShape.REMOTE, LIGHT, LIGHT, listOf(Color(0xFF6FB7E9)))
        "wiiu" -> ArtStyle(ArtShape.HANDHELD_H, LIGHT, LIGHT, listOf(BLACK), screen = Color(0xFF7FB6E0), sticks = 2)
        "gb" -> ArtStyle(ArtShape.HANDHELD_V, Color(0xFFCFCDC4), Color(0xFF6B6B7E), listOf(Color(0xFF9B2D5A)), screen = Color(0xFF9BBC0F))
        "gbc" -> ArtStyle(ArtShape.HANDHELD_V, Color(0xFFB63A7A), Color(0xFF34343C), listOf(BLACK), screen = Color(0xFFB9D7A0))
        "pokemini" -> ArtStyle(ArtShape.HANDHELD_V, Color(0xFFE5B92E), Color(0xFF34343C), listOf(BLUE), screen = Color(0xFFBFD3B0))
        "gba" -> ArtStyle(ArtShape.HANDHELD_H, Color(0xFF5C4DB1), Color(0xFF2E2E36), listOf(Color(0xFF8E80D8)), screen = Color(0xFF9FB6D6))
        "gamegear" -> ArtStyle(ArtShape.HANDHELD_H, BLACK, Color(0xFF45454E), listOf(BLUE), screen = Color(0xFF8DA6C8))
        "lynx" -> ArtStyle(ArtShape.HANDHELD_H, Color(0xFF3A3A40), Color(0xFF26262B), listOf(Color(0xFFE0A63A)), screen = Color(0xFF9DB0C0))
        "psp" -> ArtStyle(ArtShape.HANDHELD_H, BLACK, Color(0xFF1C1C20), listOf(GREEN, RED, Color(0xFFE07BB5), BLUE), screen = Color(0xFF6E8FB8), sticks = 1)
        "wonderswan" -> ArtStyle(ArtShape.HANDHELD_H, Color(0xFF9EA7B0), Color(0xFF4A4F56), listOf(BLACK), screen = Color(0xFFB8C4A8))
        "ngp" -> ArtStyle(ArtShape.HANDHELD_H, Color(0xFF7A5A4C), Color(0xFF2E2E36), listOf(LIGHT), screen = Color(0xFFB2C49A))
        "virtualboy" -> ArtStyle(ArtShape.HANDHELD_H, Color(0xFF2B2B30), Color(0xFF1A1A1E), listOf(RED), screen = Color(0xFFB71C1C))
        "nds" -> ArtStyle(ArtShape.CLAMSHELL, Color(0xFFBFC3C8), Color(0xFF9EA3A9), listOf(BLACK), screen = Color(0xFF9FB6D6))
        "n3ds" -> ArtStyle(ArtShape.CLAMSHELL, Color(0xFFC62E2E), Color(0xFFA82424), listOf(BLACK), screen = Color(0xFF9FB6D6), sticks = 1)
        "arcade" -> ArtStyle(ArtShape.ARCADE, Color(0xFF2E2E36), Color(0xFF45454F), listOf(RED, YELLOW, GREEN, BLUE, LIGHT, PURPLE), buttonCount = 6)
        "neogeo" -> ArtStyle(ArtShape.ARCADE, BLACK, Color(0xFF3C3C44), listOf(RED, YELLOW, GREEN, BLUE), buttonCount = 4)
        "atari2600", "atari7800" -> ArtStyle(ArtShape.JOYSTICK, BLACK, BLACK, listOf(RED))
        "c64" -> ArtStyle(ArtShape.KEYBOARD, Color(0xFF8D7B68), Color(0xFF5A4E44), listOf(Color(0xFFD9CFC0)))
        "msx" -> ArtStyle(ArtShape.KEYBOARD, BLACK, Color(0xFF45454E), listOf(Color(0xFFBDBDC4)))
        "dos", "scummvm" -> ArtStyle(ArtShape.KEYBOARD, Color(0xFFE3DCCB), Color(0xFFBFB6A2), listOf(Color(0xFFF4F0E6)))
        else -> when (system.kind) {
            SystemKind.ROMS -> ArtStyle(ArtShape.PAD_DUAL, Color(0xFF3A3A42), Color(0xFF3A3A42), listOf(accent, accent, accent, accent), sticks = 2)
            else -> ArtStyle(ArtShape.STAR, accent)
        }
    }
}

/** Dibuja el mando de [system]. [accent] se usa para sistemas sin ilustración propia. */
@Composable
fun ControllerArt(system: GameSystem, accent: Color, modifier: Modifier = Modifier) {
    val style = ControllerArts.styleFor(system, accent)
    Canvas(modifier) {
        val sc = minOf(size.width / 200f, size.height / 130f)
        val ox = (size.width - 200f * sc) / 2f
        val oy = (size.height - 130f * sc) / 2f
        Pen(this, sc, ox, oy).draw(style)
    }
}

private class Pen(val d: DrawScope, val k: Float, val ox: Float, val oy: Float) {
    fun o(x: Float, y: Float) = Offset(ox + x * k, oy + y * k)
    fun sz(w: Float, h: Float) = Size(w * k, h * k)

    fun shade(c: Color, f: Float): Color = if (f >= 0) lerp(c, Color.White, f) else lerp(c, Color.Black, -f)
    private fun lerp(a: Color, b: Color, t: Float) = Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, a.alpha)

    fun body(x: Float, y: Float, w: Float, h: Float, r: Float, c: Color, outline: Boolean = true) {
        val brush = Brush.verticalGradient(listOf(shade(c, 0.12f), c, shade(c, -0.12f)), startY = oy + y * k, endY = oy + (y + h) * k)
        d.drawRoundRect(brush, o(x, y), sz(w, h), CornerRadius(r * k))
        if (outline) d.drawRoundRect(shade(c, -0.3f), o(x, y), sz(w, h), CornerRadius(r * k), style = Stroke(1.2f * k))
    }
    fun rr(x: Float, y: Float, w: Float, h: Float, r: Float, c: Color) = d.drawRoundRect(c, o(x, y), sz(w, h), CornerRadius(r * k))
    fun circle(x: Float, y: Float, r: Float, c: Color, rim: Boolean = true) {
        d.drawCircle(Brush.radialGradient(listOf(shade(c, 0.25f), c, shade(c, -0.2f)), center = o(x - r * 0.3f, y - r * 0.3f), radius = r * k * 1.4f), r * k, o(x, y))
        if (rim) d.drawCircle(shade(c, -0.35f), r * k, o(x, y), style = Stroke(0.8f * k))
    }
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, c: Color, w: Float) = d.drawLine(c, o(x1, y1), o(x2, y2), w * k, StrokeCap.Round)
    fun shadow(cx: Float, cy: Float, w: Float, h: Float) =
        d.drawOval(Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent), center = o(cx, cy), radius = w * k / 2f), o(cx - w / 2, cy - h / 2), sz(w, h))
    fun rot(deg: Float, px: Float, py: Float, block: () -> Unit) = d.rotate(deg, o(px, py)) { block() }

    fun dpad(cx: Float, cy: Float, s: Float, c: Color) {
        val t = s / 3f
        rr(cx - s / 2, cy - t / 2, s, t, t * 0.25f, c)
        rr(cx - t / 2, cy - s / 2, t, s, t * 0.25f, c)
        d.drawCircle(shade(c, 0.15f), t * 0.28f * k, o(cx, cy))
    }
    fun stick(cx: Float, cy: Float, r: Float, base: Color) {
        d.drawCircle(shade(base, -0.35f), r * 1.25f * k, o(cx, cy))
        circle(cx, cy, r, shade(base, -0.15f))
        d.drawCircle(shade(base, 0.08f), r * 0.55f * k, o(cx, cy), style = Stroke(0.8f * k))
    }
    fun diamond(cx: Float, cy: Float, off: Float, r: Float, cols: List<Color>) {
        val pos = listOf(0f to -off, off to 0f, 0f to off, -off to 0f)
        pos.forEachIndexed { i, (dx, dy) -> circle(cx + dx, cy + dy, r, cols[i % cols.size]) }
    }
    fun pill(cx: Float, cy: Float, w: Float, c: Color, deg: Float = -20f) = rot(deg, cx, cy) { rr(cx - w / 2, cy - 2.2f, w, 4.4f, 2.2f, c) }
    fun screen(x: Float, y: Float, w: Float, h: Float, c: Color) {
        d.drawRoundRect(Brush.linearGradient(listOf(shade(c, 0.25f), c, shade(c, -0.25f)), o(x, y), o(x + w, y + h)), o(x, y), sz(w, h), CornerRadius(2f * k))
        d.drawRoundRect(Color.White.copy(alpha = 0.18f), o(x + 2, y + 2), sz(w * 0.45f, h * 0.18f), CornerRadius(2f * k))
    }

    fun draw(s: ArtStyle) {
        when (s.shape) {
            ArtShape.PAD_RECT -> padRect(s)
            ArtShape.PAD_DOGBONE -> dogbone(s)
            ArtShape.PAD_CRESCENT -> crescent(s)
            ArtShape.PAD_DUAL -> dual(s)
            ArtShape.PAD_TRIDENT -> trident(s)
            ArtShape.REMOTE -> remote(s)
            ArtShape.HANDHELD_V -> handheldV(s)
            ArtShape.HANDHELD_H -> handheldH(s)
            ArtShape.CLAMSHELL -> clamshell(s)
            ArtShape.ARCADE -> arcade(s)
            ArtShape.JOYSTICK -> joystick(s)
            ArtShape.KEYBOARD -> keyboard(s)
            ArtShape.STAR -> star(s)
        }
    }

    private fun padRect(s: ArtStyle) {
        shadow(100f, 112f, 180f, 18f)
        body(12f, 36f, 176f, 70f, 6f, s.body)
        rr(20f, 46f, 160f, 52f, 4f, s.face)
        rr(30f, 54f, 40f, 36f, 4f, shade(s.face, 0.12f))
        dpad(50f, 72f, 30f, s.dark)
        rr(84f, 56f, 32f, 34f, 3f, shade(s.face, 0.08f))
        rr(88f, 74f, 10f, 4f, 2f, s.dark); rr(102f, 74f, 10f, 4f, 2f, s.dark)
        rr(124f, 60f, 50f, 26f, 4f, shade(s.face, 0.15f))
        circle(138f, 73f, 9f, s.buttons[0]); circle(161f, 73f, 9f, s.buttons.getOrElse(1) { s.buttons[0] })
    }

    private fun dogbone(s: ArtStyle) {
        shadow(100f, 112f, 175f, 18f)
        rr(28f, 30f, 40f, 12f, 6f, shade(s.body, -0.2f)); rr(132f, 30f, 40f, 12f, 6f, shade(s.body, -0.2f))
        val p = Path().apply {
            addOval(androidx.compose.ui.geometry.Rect(o(14f, 32f), o(90f, 108f)))
            addOval(androidx.compose.ui.geometry.Rect(o(110f, 32f), o(186f, 108f)))
            addRect(androidx.compose.ui.geometry.Rect(o(52f, 40f), o(148f, 100f)))
        }
        d.drawPath(p, Brush.verticalGradient(listOf(shade(s.body, 0.12f), s.body, shade(s.body, -0.14f)), oy + 32f * k, oy + 108f * k))
        d.drawCircle(shade(s.body, -0.08f), 24f * k, o(52f, 70f))
        dpad(52f, 70f, 34f, s.dark)
        d.drawCircle(shade(s.body, -0.1f), 30f * k, o(148f, 70f))
        diamond(148f, 70f, 16f, 8.5f, s.buttons)
        pill(90f, 76f, 12f, shade(s.body, -0.45f)); pill(108f, 76f, 12f, shade(s.body, -0.45f))
    }

    private fun crescent(s: ArtStyle) {
        shadow(100f, 116f, 175f, 16f)
        circle(48f, 88f, 30f, s.body, rim = false); circle(152f, 88f, 30f, s.body, rim = false)
        body(14f, 34f, 172f, 66f, 33f, s.body, outline = false)
        d.drawCircle(shade(s.body, 0.12f), 22f * k, o(52f, 68f))
        dpad(52f, 68f, 30f, shade(s.body, -0.4f))
        rr(92f, 50f, 16f, 6f, 3f, shade(s.body, 0.35f))
        val cols = s.buttons
        if (s.buttonCount >= 6) {
            listOf(128f, 148f, 168f).forEachIndexed { i, x -> circle(x - 4f, 58f, 6f, cols[(i + 3) % cols.size]) }
        }
        listOf(124f, 146f, 168f).forEachIndexed { i, x -> circle(x - 2f, 78f, 8.5f, cols[i % cols.size]) }
    }

    private fun dual(s: ArtStyle) {
        shadow(100f, 120f, 170f, 16f)
        rr(38f, 24f, 34f, 12f, 5f, shade(s.body, -0.25f)); rr(128f, 24f, 34f, 12f, 5f, shade(s.body, -0.25f))
        rot(-16f, 52f, 82f) { body(34f, 54f, 38f, 66f, 19f, if (s.buttons.size == 2) s.buttons[0] else s.body, outline = false) }
        rot(16f, 148f, 82f) { body(128f, 54f, 38f, 66f, 19f, if (s.buttons.size == 2) s.buttons[1] else s.body, outline = false) }
        body(26f, 30f, 148f, 56f, 26f, s.face, outline = false)
        val swap = s.shape == ArtShape.PAD_DUAL && (s.sticks == 1 || s.body == Color(0xFF5B4A9C) || s.buttons.size == 2)
        // Cruceta arriba-izquierda (PlayStation) o stick arriba-izquierda (estilo GameCube / Dreamcast / Switch)
        if (swap) {
            stick(56f, 54f, 10f, s.body)
            dpad(70f, 82f, 18f, shade(s.body, -0.45f))
        } else {
            d.drawCircle(shade(s.face, -0.08f), 17f * k, o(56f, 56f))
            dpad(56f, 56f, 26f, shade(s.face, -0.5f))
        }
        if (s.body == Color(0xFF5B4A9C)) {
            circle(144f, 56f, 10f, s.buttons[0]); circle(130f, 66f, 6f, s.buttons[1])
            rr(152f, 42f, 10f, 6f, 3f, LIGHT); rr(156f, 54f, 6f, 10f, 3f, LIGHT)
        } else diamond(144f, 56f, 12f, 6.5f, s.buttons)
        if (s.sticks >= 2) {
            if (!swap) stick(80f, 80f, 10f, s.face)
            stick(120f, 80f, 10f, s.face)
        }
        if (s.body == LIGHT && s.sticks == 1) rr(86f, 38f, 28f, 30f, 4f, shade(s.body, -0.25f))
        rr(88f, 48f, 9f, 4f, 2f, shade(s.face, -0.4f)); rr(103f, 48f, 9f, 4f, 2f, shade(s.face, -0.4f))
    }

    private fun trident(s: ArtStyle) {
        shadow(100f, 122f, 160f, 14f)
        rot(-14f, 42f, 80f) { body(24f, 50f, 38f, 64f, 19f, s.body, outline = false) }
        rot(14f, 158f, 80f) { body(138f, 50f, 38f, 64f, 19f, s.body, outline = false) }
        body(84f, 56f, 32f, 66f, 16f, s.body, outline = false)
        body(16f, 28f, 168f, 46f, 23f, s.body, outline = false)
        d.drawCircle(shade(s.body, -0.08f), 15f * k, o(46f, 50f))
        dpad(46f, 50f, 24f, shade(s.body, -0.45f))
        stick(100f, 76f, 9f, s.body)
        circle(100f, 48f, 5f, s.buttons[3])
        circle(140f, 62f, 8f, s.buttons[0]); circle(128f, 50f, 7f, s.buttons[1])
        val c = s.buttons[2]
        circle(162f, 38f, 4.5f, c); circle(162f, 56f, 4.5f, c); circle(153f, 47f, 4.5f, c); circle(171f, 47f, 4.5f, c)
    }

    private fun remote(s: ArtStyle) {
        shadow(110f, 124f, 140f, 12f)
        d.drawPath(Path().apply {
            moveTo(ox + 92f * k, oy + 118f * k)
            cubicTo(ox + 100f * k, oy + 132f * k, ox + 140f * k, oy + 130f * k, ox + 142f * k, oy + 112f * k)
        }, shade(s.body, -0.35f), style = Stroke(2f * k))
        rot(12f, 140f, 80f) {
            body(124f, 42f, 36f, 74f, 18f, s.body)
            stick(142f, 56f, 8f, s.body)
            rr(130f, 34f, 24f, 10f, 5f, shade(s.body, -0.2f))
        }
        body(68f, 6f, 38f, 116f, 14f, s.body)
        dpad(87f, 30f, 18f, shade(s.body, -0.4f))
        circle(87f, 52f, 7f, shade(s.body, -0.05f))
        circle(80f, 70f, 2.5f, shade(s.body, -0.3f)); circle(94f, 70f, 2.5f, shade(s.body, -0.3f))
        circle(87f, 86f, 4.5f, shade(s.body, -0.1f)); circle(87f, 98f, 4.5f, shade(s.body, -0.1f))
        repeat(4) { i -> d.drawCircle(s.buttons[0], 1.4f * k, o(78f + i * 6f, 114f)) }
    }

    private fun handheldV(s: ArtStyle) {
        shadow(100f, 126f, 100f, 10f)
        val p = Path().apply {
            addRoundRect(RoundRect(androidx.compose.ui.geometry.Rect(o(56f, 4f), o(144f, 124f)),
                CornerRadius(6f * k), CornerRadius(6f * k), CornerRadius(26f * k), CornerRadius(6f * k)))
        }
        d.drawPath(p, Brush.verticalGradient(listOf(shade(s.body, 0.1f), s.body, shade(s.body, -0.12f)), oy + 4f * k, oy + 124f * k))
        d.drawPath(p, shade(s.body, -0.3f), style = Stroke(1.2f * k))
        rr(64f, 12f, 72f, 54f, 5f, s.face)
        screen(76f, 18f, 48f, 42f, s.screen)
        dpad(78f, 88f, 22f, BLACK)
        circle(128f, 84f, 6.5f, s.buttons[0]); circle(114f, 92f, 6.5f, s.buttons[0])
        pill(94f, 108f, 10f, shade(s.body, -0.35f), -25f); pill(108f, 108f, 10f, shade(s.body, -0.35f), -25f)
        repeat(5) { i -> line(120f + i * 4f, 116f - i * 1.5f, 128f + i * 4f, 112f - i * 1.5f, shade(s.body, -0.25f), 1.4f) }
    }

    private fun handheldH(s: ArtStyle) {
        shadow(100f, 112f, 180f, 14f)
        body(8f, 32f, 184f, 72f, 30f, s.body)
        val wide = s.sticks == 2
        val sw = if (wide) 92f else 78f
        rr(100f - sw / 2 - 6f, 38f, sw + 12f, 60f, 6f, s.face)
        screen(100f - sw / 2, 44f, sw, 48f, s.screen)
        if (s.sticks >= 1) stick(32f, 52f, 7f, s.body)
        dpad(34f, if (s.sticks >= 1) 80f else 68f, 22f, shade(s.body, -0.5f))
        if (s.buttons.size >= 4) diamond(166f, 66f, 10f, 5.5f, s.buttons)
        else { circle(170f, 62f, 7f, s.buttons[0]); circle(156f, 74f, 7f, s.buttons[0]) }
        if (wide) stick(168f, 88f, 7f, s.body)
    }

    private fun clamshell(s: ArtStyle) {
        shadow(100f, 126f, 140f, 10f)
        body(44f, 4f, 112f, 58f, 7f, s.face)
        rr(56f, 10f, 88f, 46f, 3f, BLACK)
        screen(60f, 13f, 80f, 40f, s.screen)
        rr(44f, 60f, 112f, 6f, 3f, shade(s.body, -0.3f))
        body(44f, 64f, 112f, 58f, 7f, s.body)
        rr(72f, 70f, 56f, 44f, 3f, BLACK)
        screen(75f, 73f, 50f, 38f, shade(s.screen, -0.1f))
        if (s.sticks >= 1) stick(57f, 78f, 6f, s.body)
        dpad(57f, if (s.sticks >= 1) 100f else 86f, 16f, shade(s.body, -0.55f))
        diamond(143f, 88f, 7f, 3.6f, listOf(LIGHT))
    }

    private fun arcade(s: ArtStyle) {
        shadow(100f, 116f, 196f, 14f)
        val top = Path().apply {
            moveTo(ox + 22f * k, oy + 58f * k); lineTo(ox + 178f * k, oy + 58f * k)
            lineTo(ox + 194f * k, oy + 96f * k); lineTo(ox + 6f * k, oy + 96f * k); close()
        }
        d.drawPath(top, Brush.verticalGradient(listOf(shade(s.face, 0.15f), s.face), oy + 58f * k, oy + 96f * k))
        rr(6f, 96f, 188f, 16f, 3f, s.body)
        d.drawOval(shade(s.face, -0.4f), o(36f, 72f), sz(30f, 12f))
        line(51f, 78f, 51f, 40f, Color(0xFF9A9AA2), 4f)
        circle(51f, 36f, 11f, s.buttons[0])
        val cols = s.buttons
        if (s.buttonCount >= 6) {
            listOf(104f, 128f, 152f).forEachIndexed { i, x -> circle(x, 68f - i * 2f, 8f, cols[i]) }
            listOf(108f, 132f, 156f).forEachIndexed { i, x -> circle(x, 86f - i * 2f, 8f, cols[i + 3]) }
        } else listOf(100f, 122f, 145f, 168f).forEachIndexed { i, x -> circle(x, 80f - listOf(0f, 8f, 10f, 8f)[i], 8f, cols[i]) }
    }

    private fun joystick(s: ArtStyle) {
        shadow(100f, 120f, 110f, 12f)
        body(52f, 70f, 96f, 44f, 8f, s.body)
        rr(56f, 72f, 88f, 6f, 3f, shade(s.body, 0.15f))
        circle(68f, 82f, 7f, s.buttons[0])
        d.drawOval(shade(s.body, 0.2f), o(86f, 82f), sz(28f, 12f))
        rr(96f, 22f, 8f, 66f, 4f, s.body)
        circle(100f, 22f, 6f, shade(s.body, 0.1f))
    }

    private fun keyboard(s: ArtStyle) {
        shadow(96f, 118f, 186f, 14f)
        body(6f, 50f, 150f, 60f, 6f, s.body)
        rr(12f, 56f, 138f, 48f, 3f, s.face)
        for (row in 0 until 4) for (col in 0 until 13) {
            val x = 15f + col * 10.4f + (row % 2) * 2.5f
            if (x < 145f) rr(x, 59f + row * 10.5f, 8.4f, 8.4f, 1.5f, s.buttons[0])
        }
        rr(40f, 101f, 70f, 3f, 1.5f, s.buttons[0])
        body(164f, 58f, 30f, 46f, 15f, s.body)
        line(179f, 58f, 179f, 74f, shade(s.body, -0.3f), 1.2f)
        d.drawPath(Path().apply {
            moveTo(ox + 179f * k, oy + 58f * k)
            cubicTo(ox + 179f * k, oy + 40f * k, ox + 150f * k, oy + 40f * k, ox + 150f * k, oy + 50f * k)
        }, shade(s.body, -0.35f), style = Stroke(1.4f * k))
    }

    private fun star(s: ArtStyle) {
        val cx = 100f; val cy = 66f
        val p = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) 48f else 20f
            val a = Math.toRadians((-90.0 + i * 36.0))
            val x = ox + (cx + r * kotlin.math.cos(a).toFloat()) * k
            val y = oy + (cy + r * kotlin.math.sin(a).toFloat()) * k
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        shadow(100f, 118f, 90f, 10f)
        d.drawPath(p, Brush.verticalGradient(listOf(shade(s.body, 0.3f), s.body, shade(s.body, -0.2f)), oy + 18f * k, oy + 114f * k))
        d.drawPath(p, shade(s.body, -0.35f), style = Stroke(1.4f * k))
    }
}
