package com.mire.bounce

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Generates all sound effects and music as WAV data, so the app needs no audio files. */
object Synth {
    const val RATE = 22050
    private const val SQUARE = 0
    private const val TRI = 1
    private const val SAW = 2
    private const val NOISE = 3

    val SFX_NAMES = listOf("jump", "ring", "spring", "die", "win", "over", "click")
    val MUSIC_NAMES = listOf("music_menu", "music_game")

    private class Chord(val root: Int, val third: Int)

    private val rnd = Random(1)

    fun build(name: String): ByteArray {
        val data: FloatArray = when (name) {
            "jump" -> sweep(280.0, 720.0, 0.13, SQUARE, 0.35f)
            "ring" -> concat(
                sweep(988.0, 988.0, 0.05, SQUARE, 0.3f),
                sweep(1319.0, 1319.0, 0.12, SQUARE, 0.3f)
            )
            "spring" -> sweep(180.0, 900.0, 0.2, TRI, 0.6f)
            "die" -> mix(
                sweep(600.0, 60.0, 0.6, SQUARE, 0.35f),
                sweep(0.0, 0.0, 0.25, NOISE, 0.3f)
            )
            "win" -> concat(
                sweep(523.0, 523.0, 0.11, SQUARE, 0.3f),
                sweep(659.0, 659.0, 0.11, SQUARE, 0.3f),
                sweep(784.0, 784.0, 0.11, SQUARE, 0.3f),
                sweep(1047.0, 1047.0, 0.4, SQUARE, 0.3f)
            )
            "over" -> concat(
                sweep(440.0, 440.0, 0.25, TRI, 0.5f),
                sweep(349.0, 349.0, 0.25, TRI, 0.5f),
                sweep(294.0, 294.0, 0.25, TRI, 0.5f),
                sweep(220.0, 200.0, 0.6, TRI, 0.5f)
            )
            "click" -> sweep(900.0, 900.0, 0.04, SQUARE, 0.25f)
            "music_menu" -> music(
                96, listOf(Chord(60, 4), Chord(57, 3), Chord(53, 4), Chord(55, 4)),
                2, TRI, 0.30f, 0.30f, false
            )
            "music_game" -> music(
                150, listOf(Chord(57, 3), Chord(53, 4), Chord(60, 4), Chord(55, 4)),
                4, SQUARE, 0.16f, 0.28f, true
            )
            else -> FloatArray(0)
        }
        return wav(toPcm(data))
    }

    // ------------------------------------------------------------ building blocks

    private fun osc(wave: Int, phase: Double): Double = when (wave) {
        SQUARE -> if (phase < 0.5) 1.0 else -1.0
        TRI -> 4.0 * abs(phase - 0.5) - 1.0
        SAW -> 2.0 * phase - 1.0
        else -> 0.0
    }

    private fun midi(n: Int): Double = 440.0 * 2.0.pow((n - 69) / 12.0)

    private fun sweep(f0: Double, f1: Double, dur: Double, wave: Int, vol: Float): FloatArray {
        val n = (dur * RATE).toInt()
        val out = FloatArray(n)
        var phase = 0.0
        for (i in 0 until n) {
            val t = i.toDouble() / n
            val f = f0 + (f1 - f0) * t
            phase += f / RATE
            if (phase >= 1.0) phase -= 1.0
            val env = (1.0 - t) * min(1.0, i / (0.004 * RATE))
            val s = if (wave == NOISE) rnd.nextDouble() * 2.0 - 1.0 else osc(wave, phase)
            out[i] = (s * env * vol).toFloat()
        }
        return out
    }

    private fun concat(vararg parts: FloatArray): FloatArray {
        var n = 0
        for (p in parts) n += p.size
        val out = FloatArray(n)
        var pos = 0
        for (p in parts) {
            p.copyInto(out, pos)
            pos += p.size
        }
        return out
    }

    private fun mix(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(max(a.size, b.size))
        for (i in a.indices) out[i] += a[i]
        for (i in b.indices) out[i] += b[i]
        return out
    }

    private fun addNote(buf: FloatArray, start: Int, len: Int, freq: Double, vol: Float, wave: Int) {
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val phase = (freq * i / RATE) % 1.0
            val attack = min(1.0, i / (0.003 * RATE))
            val decay = exp(-3.0 * i / len)
            val release = min(1.0, (len - i) / (0.004 * RATE))
            buf[idx] += (osc(wave, phase) * attack * decay * release * vol).toFloat()
        }
    }

    private fun addNoise(buf: FloatArray, start: Int, len: Int, vol: Float) {
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val decay = exp(-5.0 * i / len)
            buf[idx] += ((rnd.nextDouble() * 2.0 - 1.0) * decay * vol).toFloat()
        }
    }

    private fun music(
        bpm: Int, prog: List<Chord>, repeats: Int,
        leadWave: Int, leadVol: Float, bassVol: Float, drums: Boolean
    ): FloatArray {
        val stepN = (60.0 / bpm / 2.0 * RATE).toInt()   // one eighth note
        val bars = prog.size * repeats
        val buf = FloatArray(bars * 8 * stepN)
        for (bar in 0 until bars) {
            val ch = prog[bar % prog.size]
            val second = bar >= bars / 2
            val tones = intArrayOf(
                ch.root + 12, ch.root + 12 + ch.third, ch.root + 19,
                ch.root + 24, ch.root + 24 + ch.third
            )
            val pat = if (second) intArrayOf(2, 3, 2, 4, 3, 2, 1, 2) else intArrayOf(0, 1, 2, 1, 0, 1, 2, 3)
            for (s in 0 until 8) {
                val start = (bar * 8 + s) * stepN
                addNote(buf, start, (stepN * 0.9).toInt(), midi(tones[pat[s]]), leadVol, leadWave)
                if (s % 2 == 0) {
                    val bn = if (s == 6) ch.root - 5 else ch.root - 12
                    addNote(buf, start, (stepN * 1.8).toInt(), midi(bn), bassVol, TRI)
                }
                if (drums) {
                    if (s == 4) addNoise(buf, start, (stepN * 0.8).toInt(), 0.22f)
                    else addNoise(buf, start, (stepN * 0.25).toInt(), 0.08f)
                }
            }
        }
        return buf
    }

    private fun toPcm(d: FloatArray): ShortArray {
        var peak = 0f
        for (v in d) peak = max(peak, abs(v))
        val g = if (peak > 0.9f) 0.9f / peak else 1f
        return ShortArray(d.size) { i ->
            (d[i] * g * 32767f).toInt().coerceIn(-32768, 32767).toShort()
        }
    }

    private fun wav(pcm: ShortArray): ByteArray {
        val dataLen = pcm.size * 2
        val bb = ByteBuffer.allocate(44 + dataLen).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray())
        bb.putInt(36 + dataLen)
        bb.put("WAVE".toByteArray())
        bb.put("fmt ".toByteArray())
        bb.putInt(16)
        bb.putShort(1.toShort())
        bb.putShort(1.toShort())
        bb.putInt(RATE)
        bb.putInt(RATE * 2)
        bb.putShort(2.toShort())
        bb.putShort(16.toShort())
        bb.put("data".toByteArray())
        bb.putInt(dataLen)
        for (s in pcm) bb.putShort(s)
        return bb.array()
    }
}
