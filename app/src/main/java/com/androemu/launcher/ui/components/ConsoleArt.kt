package com.androemu.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.androemu.launcher.model.GameSystem

/**
 * Ilustraciones originales de las consolas (no de sus mandos), en perspectiva sencilla.
 * Las portátiles, el arcade y los ordenadores reutilizan su dibujo de [ControllerArt].
 */
@Composable
fun ConsoleArt(system: GameSystem, accent: Color, modifier: Modifier = Modifier) {
    val style = ControllerArts.styleFor(system, accent)
    Canvas(modifier) {
        val sc = minOf(size.width / 200f, size.height / 130f)
        val ox = (size.width - 200f * sc) / 2f
        val oy = (size.height - 130f * sc) / 2f
        val pen = Pen(this, sc, ox, oy)
        if (!pen.console(system.id, accent)) {
            when (style.shape) {
                ArtShape.ARCADE -> pen.cabinet(style)
                else -> pen.draw(style)
            }
        }
    }
}

private val GRAY = Color(0xFFCFCFD4)
private val LIGHT = Color(0xFFEDEDF0)
private val BLACK = Color(0xFF2A2A2F)
private val RED = Color(0xFFD83A3A)
private val PURPLE = Color(0xFF7E64C8)
private val BLUE_LED = Color(0xFF4FC3F7)
private val GREEN_LED = Color(0xFF66BB6A)

/** Caja en perspectiva: cara frontal (x, y, w, h) y fondo [depth]. Devuelve el origen de la tapa. */
private fun Pen.box3d(x: Float, y: Float, w: Float, h: Float, depth: Float, c: Color, r: Float = 3f) {
    val sk = depth * 0.55f
    val dp = depth * 0.45f
    val top = Path().apply {
        moveTo(ox + x * k, oy + y * k); lineTo(ox + (x + w) * k, oy + y * k)
        lineTo(ox + (x + w + sk) * k, oy + (y - dp) * k); lineTo(ox + (x + sk) * k, oy + (y - dp) * k); close()
    }
    val side = Path().apply {
        moveTo(ox + (x + w) * k, oy + y * k); lineTo(ox + (x + w + sk) * k, oy + (y - dp) * k)
        lineTo(ox + (x + w + sk) * k, oy + (y + h - dp) * k); lineTo(ox + (x + w) * k, oy + (y + h) * k); close()
    }
    d.drawPath(top, Brush.verticalGradient(listOf(shade(c, 0.22f), shade(c, 0.08f)), oy + (y - dp) * k, oy + y * k))
    d.drawPath(side, shade(c, -0.22f))
    body(x, y, w, h, r, c, outline = false)
    d.drawPath(top, shade(c, -0.25f), style = Stroke(0.8f * k))
}

/** Punto sobre la tapa de una caja: u (0..1 a lo ancho), v (0 = borde frontal, 1 = fondo). */
private fun topPoint(x: Float, y: Float, w: Float, depth: Float, u: Float, v: Float): Pair<Float, Float> =
    (x + w * u + depth * 0.55f * v) to (y - depth * 0.45f * v)

private fun Pen.lid(cx: Float, cy: Float, rw: Float, rh: Float, c: Color) {
    d.drawOval(shade(c, -0.12f), o(cx - rw, cy - rh), sz(rw * 2, rh * 2))
    d.drawOval(Brush.verticalGradient(listOf(shade(c, 0.2f), c), oy + (cy - rh) * k, oy + (cy + rh) * k), o(cx - rw * 0.92f, cy - rh * 0.92f), sz(rw * 1.84f, rh * 1.84f))
    d.drawOval(shade(c, -0.2f), o(cx - rw * 0.25f, cy - rh * 0.25f), sz(rw * 0.5f, rh * 0.5f), style = Stroke(0.8f * k))
}

private fun Pen.led(x: Float, y: Float, c: Color) {
    d.drawCircle(c.copy(alpha = 0.35f), 3.2f * k, o(x, y))
    d.drawCircle(c, 1.6f * k, o(x, y))
}

private fun Pen.ports(x: Float, y: Float, count: Int, gap: Float, c: Color) =
    repeat(count) { i -> rr(x + i * gap, y, 8f, 5f, 1.5f, shade(c, -0.45f)) }

/** Dibuja la consola si tiene ilustración propia; false para usar la del mando. */
internal fun Pen.console(id: String, accent: Color): Boolean {
    when (id) {
        "nes" -> {
            shadow(105f, 112f, 175f, 14f)
            box3d(22f, 62f, 150f, 46f, 40f, GRAY)
            rr(22f, 86f, 150f, 22f, 2f, shade(GRAY, -0.55f))
            rr(58f, 66f, 78f, 16f, 2f, shade(GRAY, -0.1f))
            line(60f, 74f, 134f, 74f, shade(GRAY, -0.25f), 0.8f)
            rr(30f, 92f, 14f, 6f, 1.5f, GRAY); rr(48f, 92f, 14f, 6f, 1.5f, GRAY)
            led(32f, 72f, RED)
            ports(120f, 93f, 2, 14f, GRAY)
        }
        "mastersystem" -> {
            shadow(105f, 112f, 175f, 14f)
            box3d(22f, 66f, 150f, 40f, 40f, BLACK)
            line(22f, 72f, 172f, 72f, RED, 2f)
            rr(70f, 52f, 50f, 7f, 2f, shade(BLACK, -0.4f))
            led(150f, 90f, RED); ports(30f, 92f, 2, 14f, LIGHT)
        }
        "snes" -> {
            shadow(105f, 114f, 170f, 14f)
            box3d(22f, 72f, 150f, 36f, 40f, GRAY, 6f)
            val (tx, ty) = topPoint(22f, 72f, 150f, 40f, 0.3f, 0.25f)
            box3d(tx, ty, 62f, 8f, 20f, shade(GRAY, 0.04f))
            rr(tx + 10f, ty - 6f, 44f, 4f, 2f, shade(GRAY, -0.6f))
            val (lx, ly) = topPoint(22f, 72f, 150f, 40f, 0.08f, 0.4f)
            rr(lx, ly - 2f, 14f, 6f, 3f, PURPLE)
            val (rx, ry) = topPoint(22f, 72f, 150f, 40f, 0.8f, 0.4f)
            rr(rx, ry - 2f, 14f, 6f, 3f, PURPLE)
            ports(36f, 94f, 2, 14f, GRAY); led(152f, 90f, RED)
        }
        "megadrive", "segacd", "sega32x" -> {
            shadow(105f, 116f, 170f, 14f)
            if (id == "segacd") box3d(30f, 96f, 140f, 14f, 40f, shade(BLACK, 0.06f))
            box3d(22f, 74f, 150f, 28f, 40f, BLACK, 8f)
            val (cx, cy) = topPoint(22f, 74f, 150f, 40f, 0.45f, 0.5f)
            lid(cx, cy, 30f, 10f, shade(BLACK, 0.1f))
            rr(cx - 16f, cy - 3f, 32f, 5f, 2f, shade(BLACK, -0.5f))
            if (id == "sega32x") {
                box3d(cx - 18f, cy - 18f, 36f, 16f, 14f, BLACK)
                led(cx - 10f, cy - 10f, RED)
            }
            led(150f, 88f, RED); ports(34f, 90f, 2, 14f, shade(BLACK, 0.5f))
        }
        "n64" -> {
            shadow(105f, 116f, 175f, 14f)
            box3d(22f, 76f, 150f, 28f, 44f, Color(0xFF4A4A52), 8f)
            val (cx, cy) = topPoint(22f, 76f, 150f, 44f, 0.4f, 0.55f)
            box3d(cx - 18f, cy, 36f, 8f, 12f, shade(Color(0xFF4A4A52), 0.08f))
            rr(cx - 12f, cy - 4f, 24f, 4f, 2f, BLACK)
            ports(46f, 92f, 4, 28f, Color(0xFF4A4A52))
            led(36f, 84f, RED)
        }
        "pcengine" -> {
            shadow(100f, 112f, 110f, 12f)
            box3d(52f, 76f, 92f, 28f, 44f, LIGHT)
            val (cx, cy) = topPoint(52f, 76f, 92f, 44f, 0.3f, 0.5f)
            rr(cx - 2f, cy - 3f, 34f, 6f, 2f, shade(LIGHT, -0.5f))
            rr(52f, 96f, 92f, 8f, 1f, shade(LIGHT, -0.15f))
            led(132f, 86f, RED)
        }
        "neogeo" -> {
            shadow(105f, 114f, 180f, 14f)
            box3d(14f, 76f, 166f, 30f, 44f, BLACK)
            line(14f, 82f, 180f, 82f, Color(0xFFD4AF37), 1.6f)
            val (cx, cy) = topPoint(14f, 76f, 166f, 44f, 0.35f, 0.5f)
            rr(cx, cy - 3f, 56f, 6f, 2f, shade(BLACK, -0.5f))
            ports(26f, 92f, 2, 14f, shade(BLACK, 0.5f)); led(168f, 92f, RED)
        }
        "atari2600", "atari7800" -> {
            shadow(105f, 114f, 175f, 14f)
            val base = if (id == "atari2600") BLACK else Color(0xFF3A3A40)
            box3d(22f, 76f, 150f, 28f, 44f, base)
            if (id == "atari2600") rr(22f, 88f, 150f, 16f, 1f, Color(0xFF7A4E2D))
            else line(22f, 84f, 172f, 84f, Color(0xFFB0B0B8), 2f)
            val (cx, cy) = topPoint(22f, 76f, 150f, 44f, 0.4f, 0.6f)
            rr(cx, cy - 3f, 40f, 6f, 2f, shade(base, -0.5f))
            repeat(4) { i -> val (sx, sy) = topPoint(22f, 76f, 150f, 44f, 0.08f + i * 0.08f, 0.15f); rr(sx, sy - 3f, 4f, 6f, 1f, Color(0xFFB0B0B8)) }
        }
        "psx" -> {
            shadow(105f, 114f, 175f, 14f)
            box3d(22f, 76f, 150f, 28f, 46f, GRAY, 5f)
            val (cx, cy) = topPoint(22f, 76f, 150f, 46f, 0.32f, 0.55f)
            lid(cx, cy, 34f, 11f, GRAY)
            val (bx, by) = topPoint(22f, 76f, 150f, 46f, 0.78f, 0.45f)
            d.drawOval(shade(GRAY, -0.15f), o(bx, by - 3f), sz(9f, 5f)); d.drawOval(shade(GRAY, -0.15f), o(bx + 13f, by - 3f), sz(9f, 5f))
            ports(30f, 94f, 2, 14f, GRAY); led(160f, 86f, GREEN_LED)
        }
        "saturn" -> {
            val c = Color(0xFF3E3E46)
            shadow(105f, 114f, 175f, 14f)
            box3d(22f, 76f, 150f, 28f, 46f, c, 6f)
            val (cx, cy) = topPoint(22f, 76f, 150f, 46f, 0.42f, 0.55f)
            lid(cx, cy, 34f, 11f, c)
            ports(30f, 94f, 2, 14f, shade(c, 0.4f)); led(160f, 86f, GREEN_LED)
        }
        "dreamcast" -> {
            shadow(105f, 116f, 140f, 14f)
            box3d(40f, 72f, 116f, 34f, 50f, LIGHT, 6f)
            val (cx, cy) = topPoint(40f, 72f, 116f, 50f, 0.5f, 0.55f)
            lid(cx, cy, 34f, 12f, LIGHT)
            d.drawCircle(accent, 3.5f * k, o(cx, cy), style = Stroke(1.6f * k))
            ports(52f, 94f, 4, 22f, LIGHT)
        }
        "ps2" -> {
            shadow(105f, 112f, 180f, 12f)
            box3d(16f, 80f, 160f, 24f, 46f, BLACK, 2f)
            repeat(6) { i -> line(20f, 84f + i * 3f, 172f, 84f + i * 3f, shade(BLACK, 0.15f), 0.6f) }
            rr(40f, 88f, 80f, 3f, 1f, shade(BLACK, 0.3f))
            led(162f, 90f, BLUE_LED); led(162f, 98f, GREEN_LED)
            ports(130f, 96f, 2, 12f, shade(BLACK, 0.6f))
        }
        "ps3" -> {
            val c = Color(0xFF1E1E22)
            shadow(105f, 112f, 180f, 12f)
            box3d(16f, 82f, 160f, 22f, 48f, c, 10f)
            val (hx, hy) = topPoint(16f, 82f, 160f, 48f, 0.1f, 0.7f)
            line(hx, hy, hx + 120f, hy, Color.White.copy(alpha = 0.25f), 2f)
            rr(40f, 90f, 90f, 2.5f, 1f, shade(c, 0.35f))
            led(160f, 92f, BLUE_LED)
        }
        "gc" -> {
            val c = Color(0xFF5B4A9C)
            shadow(108f, 116f, 120f, 14f)
            box3d(56f, 52f, 76f, 58f, 44f, c, 4f)
            val (cx, cy) = topPoint(56f, 52f, 76f, 44f, 0.5f, 0.5f)
            lid(cx, cy, 26f, 10f, c)
            val (hx, hy) = topPoint(56f, 52f, 76f, 44f, 0.15f, 0.95f)
            d.drawPath(Path().apply {
                moveTo(ox + hx * k, oy + hy * k)
                cubicTo(ox + hx * k, oy + (hy - 16f) * k, ox + (hx + 60f) * k, oy + (hy - 16f) * k, ox + (hx + 60f) * k, oy + hy * k)
            }, shade(c, -0.3f), style = Stroke(4f * k))
            ports(62f, 98f, 4, 16f, c)
        }
        "wii", "wiiu" -> {
            val c = if (id == "wii") LIGHT else Color(0xFF26262B)
            shadow(108f, 120f, 80f, 10f)
            if (id == "wii") {
                d.drawOval(shade(c, -0.15f), o(74f, 112f), sz(54f, 10f))
                box3d(86f, 18f, 24f, 96f, 36f, c, 4f)
                line(98f, 26f, 98f, 70f, BLUE_LED, 1.6f)
                rr(94f, 96f, 8f, 3f, 1.5f, shade(c, -0.3f))
            } else {
                box3d(24f, 78f, 140f, 26f, 44f, c, 8f)
                line(40f, 86f, 120f, 86f, shade(c, 0.4f), 1.2f)
                led(150f, 92f, BLUE_LED)
                // GamePad delante
                body(118f, 92f, 72f, 30f, 10f, LIGHT)
                screen(136f, 96f, 36f, 22f, Color(0xFF7FB6E0))
            }
        }
        "switch" -> {
            shadow(100f, 118f, 150f, 12f)
            rr(30f, 24f, 18f, 58f, 8f, Color(0xFF00BCD4))
            rr(152f, 24f, 18f, 58f, 8f, Color(0xFFFF5252))
            rr(46f, 24f, 108f, 58f, 3f, BLACK)
            screen(52f, 29f, 96f, 48f, Color(0xFF4A6A9A))
            box3d(48f, 64f, 104f, 44f, 22f, Color(0xFF34343A), 6f)
            led(140f, 100f, GREEN_LED)
        }
        "windows", "dos", "ports" -> {
            shadow(100f, 120f, 190f, 12f)
            val c = if (id == "dos") Color(0xFFE3DCCB) else Color(0xFF2E2E36)
            body(18f, 14f, 112f, 76f, 6f, c)
            screen(26f, 20f, 96f, 62f, if (id == "dos") Color(0xFF3A4A3A) else Color(0xFF3F6FB8))
            rr(62f, 90f, 24f, 12f, 2f, shade(c, -0.15f)); rr(46f, 102f, 56f, 6f, 3f, shade(c, -0.1f))
            box3d(146f, 30f, 36f, 84f, 20f, c, 3f)
            led(164f, 104f, if (id == "dos") GREEN_LED else BLUE_LED)
            rr(152f, 40f, 24f, 4f, 1f, shade(c, -0.3f)); rr(152f, 48f, 24f, 4f, 1f, shade(c, -0.3f))
        }
        else -> return false
    }
    return true
}

/** Mueble arcade (arcade / Neo Geo MVS). */
internal fun Pen.cabinet(s: ArtStyle) {
    shadow(100f, 126f, 90f, 10f)
    val body = Path().apply {
        moveTo(ox + 70f * k, oy + 4f * k); lineTo(ox + 130f * k, oy + 4f * k)
        lineTo(ox + 132f * k, oy + 64f * k); lineTo(ox + 140f * k, oy + 76f * k)
        lineTo(ox + 134f * k, oy + 124f * k); lineTo(ox + 66f * k, oy + 124f * k)
        lineTo(ox + 60f * k, oy + 76f * k); lineTo(ox + 68f * k, oy + 64f * k); close()
    }
    d.drawPath(body, Brush.verticalGradient(listOf(shade(s.body, 0.15f), s.body, shade(s.body, -0.15f)), oy + 4f * k, oy + 124f * k))
    d.drawPath(body, shade(s.body, -0.35f), style = Stroke(1.2f * k))
    rr(74f, 8f, 52f, 14f, 2f, s.buttons[0].copy(alpha = 0.85f))
    d.drawRoundRect(Color.White.copy(alpha = 0.25f), o(76f, 10f), sz(48f, 4f), androidx.compose.ui.geometry.CornerRadius(2f * k))
    rr(74f, 26f, 52f, 38f, 3f, Color(0xFF111114))
    screen(78f, 29f, 44f, 32f, Color(0xFF3F6FB8))
    rr(62f, 66f, 76f, 12f, 3f, s.face)
    line(80f, 72f, 80f, 64f, Color(0xFF9A9AA2), 2f); circle(80f, 63f, 3.5f, s.buttons[0])
    listOf(98f, 108f, 118f).forEachIndexed { i, x -> circle(x, 71f, 2.8f, s.buttons[(i + 1) % s.buttons.size]) }
    rr(88f, 92f, 24f, 18f, 2f, shade(s.body, -0.3f))
    rr(96f, 96f, 3f, 8f, 1f, Color(0xFFE0A63A)); rr(102f, 96f, 3f, 8f, 1f, Color(0xFFE0A63A))
}
