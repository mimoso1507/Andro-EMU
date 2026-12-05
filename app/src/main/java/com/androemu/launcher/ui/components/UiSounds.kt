package com.androemu.launcher.ui.components

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import com.androemu.launcher.model.GameSystem
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Sonidos de la interfaz sintetizados al vuelo (no se incluye ningún archivo de audio de terceros).
 * Cada consola tiene su propia melodía corta; si existe `<config>/media/systems/<id>.ogg|mp3|wav`
 * (o el tema define `sound`), se usa ese archivo en su lugar.
 */
object UiSounds {
    private const val RATE = 22050
    private val exec = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "ui-sounds").apply { isDaemon = true } }
    private val cache = ConcurrentHashMap<String, ShortArray>()
    private val tracks = HashMap<String, AudioTrack>()
    private var player: MediaPlayer? = null

    private enum class Wave { SQUARE, PULSE, TRIANGLE, SINE, FM, SAW, CHORUS }
    private data class Note(val semis: Int, val beats: Float)

    fun nav(volume: Int) = play("ui", "nav", volume) { synth(listOf(Note(19, 0.6f)), Wave.TRIANGLE, 330f, 0.07f, 0.35f) }
    /** Salto rápido en listas (L1/R1, L2/R2): dos golpes cortos, más graves que el de las flechas. */
    fun jump(volume: Int) = play("ui", "jump", volume) { synth(listOf(Note(12, 0.35f), Note(17, 0.5f)), Wave.TRIANGLE, 330f, 0.05f, 0.4f) }
    fun accept(volume: Int) = play("ui", "accept", volume) { synth(listOf(Note(12, 1f), Note(19, 1.4f)), Wave.TRIANGLE, 330f, 0.06f, 0.45f) }
    fun back(volume: Int) = play("ui", "back", volume) { synth(listOf(Note(12, 1f), Note(7, 1.4f)), Wave.TRIANGLE, 330f, 0.06f, 0.4f) }

    /** Melodía de la consola, o el archivo [custom] si existe. */
    fun console(system: GameSystem, volume: Int, custom: File?) {
        if (volume <= 0) return
        if (custom != null) {
            exec.execute {
                runCatching {
                    player?.release()
                    player = MediaPlayer().apply {
                        setAudioAttributes(attrs())
                        setDataSource(custom.absolutePath)
                        setVolume(volume / 100f, volume / 100f)
                        setOnCompletionListener { it.release(); if (player === it) player = null }
                        prepare(); start()
                    }
                }
            }
            return
        }
        play("console", "sys:${system.id}", volume) { jingle(system) }
    }

    fun stopConsole() = exec.execute {
        runCatching { player?.release() }; player = null
        tracks.remove("console")?.let { runCatching { it.stop(); it.release() } }
    }

    private fun attrs() = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private fun play(channel: String, key: String, volume: Int, gen: () -> ShortArray) {
        if (volume <= 0) return
        exec.execute {
            runCatching {
                val pcm = cache.getOrPut(key, gen)
                tracks.remove(channel)?.let { runCatching { it.stop(); it.release() } }
                val track = AudioTrack.Builder()
                    .setAudioAttributes(attrs())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(pcm.size * 2)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.setVolume((volume / 100f).coerceIn(0f, 1f))
                track.play()
                tracks[channel] = track
                val ms = pcm.size * 1000L / RATE + 150
                exec.schedule({
                    if (tracks[channel] === track) tracks.remove(channel)
                    runCatching { track.stop(); track.release() }
                }, ms, TimeUnit.MILLISECONDS)
            }
        }
    }

    // ---------- Síntesis ----------

    private val motifs = listOf(
        listOf(Note(0, 1f), Note(4, 1f), Note(7, 1f), Note(12, 2.5f)),
        listOf(Note(7, 1f), Note(4, 1f), Note(9, 1f), Note(12, 2.5f)),
        listOf(Note(0, 1f), Note(7, 1f), Note(12, 1f), Note(16, 2.5f)),
        listOf(Note(12, 1f), Note(7, 1f), Note(9, 1f), Note(14, 2.5f)),
        listOf(Note(0, 0.5f), Note(4, 0.5f), Note(7, 0.5f), Note(11, 0.5f), Note(12, 2.5f)),
        listOf(Note(4, 1f), Note(2, 1f), Note(7, 1f), Note(16, 2.5f)),
        listOf(Note(0, 1.5f), Note(12, 1f), Note(7, 2.5f)),
        listOf(Note(9, 1f), Note(7, 1f), Note(4, 1f), Note(12, 2.5f)),
    )

    private fun jingle(system: GameSystem): ShortArray {
        val h = abs(system.id.hashCode())
        val wave = when (system.manufacturer.lowercase().substringBefore(' ')) {
            "nintendo" -> if (system.year < 1995) Wave.SQUARE else Wave.PULSE
            "sega" -> Wave.FM
            "sony" -> Wave.CHORUS
            "nec" -> Wave.TRIANGLE
            "snk", "varios" -> Wave.SAW
            "atari", "commodore" -> Wave.SQUARE
            else -> Wave.SINE
        }
        val base = 220f * 2f.pow(((h / 8) % 7 - 3) / 12f)
        return synth(motifs[h % motifs.size], wave, base, 0.085f, 0.5f, echo = true)
    }

    private fun synth(notes: List<Note>, wave: Wave, base: Float, beat: Float, gain: Float, echo: Boolean = false): ShortArray {
        val total = notes.sumOf { (it.beats * beat * RATE).toDouble() }.toInt()
        val tail = (if (echo) 0.35f else 0.06f) * RATE
        val out = FloatArray(total + tail.toInt())
        var start = 0
        for (n in notes) {
            val f = base * 2f.pow(n.semis / 12f)
            val len = (n.beats * beat * RATE).toInt()
            val ring = (len + 0.08f * RATE).toInt().coerceAtMost(out.size - start)
            for (i in 0 until ring) {
                val t = i.toFloat() / RATE
                val env = (if (i < 0.004f * RATE) i / (0.004f * RATE) else 1f) * exp(-t * if (n === notes.last()) 5f else 9f)
                out[start + i] += osc(wave, f, t) * env
            }
            start += len
        }
        if (echo) {
            val dly = (0.12f * RATE).toInt()
            for (i in dly until out.size) out[i] += out[i - dly] * 0.3f
        }
        val peak = out.maxOf { abs(it) }.coerceAtLeast(1e-3f)
        val fade = (0.02f * RATE).toInt()
        return ShortArray(out.size) { i ->
            val fo = if (i > out.size - fade) (out.size - i).toFloat() / fade else 1f
            (out[i] / peak * gain * fo * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun osc(w: Wave, f: Float, t: Float): Float {
        val ph = (f * t) % 1f
        return when (w) {
            Wave.SQUARE -> if (ph < 0.5f) 0.6f else -0.6f
            Wave.PULSE -> if (ph < 0.25f) 0.6f else -0.6f
            Wave.TRIANGLE -> 4f * abs(ph - 0.5f) - 1f
            Wave.SINE -> sin(2 * PI * f * t).toFloat()
            Wave.FM -> sin(2 * PI * f * t + 1.8 * exp(-6.0 * t) * sin(2 * PI * f * 2 * t)).toFloat()
            Wave.SAW -> (2f * ph - 1f) * 0.7f
            Wave.CHORUS -> (sin(2 * PI * f * t) + 0.6 * sin(2 * PI * f * 1.006 * t) + 0.3 * sin(4 * PI * f * t)).toFloat() * 0.6f
        }
    }
}
