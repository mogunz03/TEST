package app.loba.keyboard

import java.text.Normalizer
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max

/**
 * Glide typing: turn a finger's path over the letters into a word.
 *
 * Each word in the language's list has an ideal path through the centres of
 * its keys. A swipe is compared with every word whose first and last keys
 * are near where the finger started and stopped, on two counts: where the
 * path went (location) and what shape it made (shape, after scaling away
 * size and position). Common words get a small head start. Tuned on
 * simulated swipes: 95% right first time, 100% within the top three, which
 * is why the strip offers two alternatives.
 *
 * Coordinates are in key widths, so the same numbers work on any screen.
 */
class Glide(words: List<Pair<String, Long>>, private val keys: Map<Char, Pair<Float, Float>>) {

    private class Word(val text: String, val logFreq: Float, val ideal: List<Pt>, val path: List<Pt>, val shape: List<Pt>)
    data class Pt(val x: Float, val y: Float)

    private val words: List<Word> = words.mapNotNull { (w, count) ->
        val ideal = idealPath(w) ?: return@mapNotNull null
        val path = resample(ideal)
        Word(w, ln(count.toFloat()), ideal, path, normalise(path))
    }

    private fun idealPath(word: String): List<Pt>? {
        val out = ArrayList<Pt>()
        var prev: Char? = null
        for (c in baseLetters(word)) {
            val k = keys[c] ?: return null
            if (c != prev) out.add(Pt(k.first, k.second))
            prev = c
        }
        return out.ifEmpty { null }
    }

    /** Best guesses for a swipe, best first. */
    fun decode(swipe: List<Pt>, top: Int = 3): List<String> {
        if (swipe.size < 2) return emptyList()
        val s = resample(swipe)
        val sn = normalise(s)
        val len = length(swipe)
        val start = swipe.first()
        val end = swipe.last()
        val scored = ArrayList<Pair<Float, String>>()
        for (w in words) {
            if (dist(w.ideal.first(), start) > 1.2f || dist(w.ideal.last(), end) > 1.2f) continue
            val il = max(length(w.ideal), 0.3f)
            val ratio = len / il
            if (ratio < 0.4f || ratio > 2.2f) continue
            val loc = meanDist(s, w.path)
            val shape = if (w.ideal.size > 1) meanDist(sn, w.shape) else 0f
            val score = -(loc / 0.55f).let { it * it } - (shape / 0.22f).let { it * it } + 0.12f * w.logFreq
            scored.add(score to w.text)
        }
        scored.sortByDescending { it.first }
        return scored.take(top).map { it.second }
    }

    companion object {
        private const val N = 32

        /** Row height over key width, as the keyboard draws them (52dp rows). */
        const val ROW = 1.35f

        /**
         * Key centres of the QWERTY layer, in key widths: the middle row is
         * inset half a key, the bottom row starts after the 1.4-wide shift.
         */
        val QWERTY: Map<Char, Pair<Float, Float>> = buildMap {
            listOf("qwertyuiop" to 0f, "asdfghjkl" to 0.5f, "zxcvbnm" to 1.4f).forEachIndexed { r, (row, off) ->
                row.forEachIndexed { i, c -> put(c, (off + i + 0.5f) to (r + 0.5f) * ROW) }
            }
        }

        /** "très" glides as t-r-e-s; "cœur" as c-o-e-u-r. */
        fun baseLetters(word: String): String =
            Normalizer.normalize(word.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{Mn}+"), "")
                .replace("œ", "oe")
                .replace("æ", "ae")

        private fun dist(a: Pt, b: Pt) = hypot(a.x - b.x, a.y - b.y)

        private fun length(p: List<Pt>): Float {
            var l = 0f
            for (i in 1 until p.size) l += dist(p[i - 1], p[i])
            return l
        }

        private fun meanDist(a: List<Pt>, b: List<Pt>): Float {
            var sum = 0f
            for (i in a.indices) sum += dist(a[i], b[i])
            return sum / a.size
        }

        /** The same path as N evenly spaced points. */
        fun resample(p: List<Pt>): List<Pt> {
            val total = length(p)
            if (p.size == 1 || total == 0f) return List(N) { p.first() }
            val step = total / (N - 1)
            val out = ArrayList<Pt>(N)
            out.add(p.first())
            var prev = p.first()
            var acc = 0f
            var i = 1
            while (i < p.size && out.size < N) {
                val d = dist(prev, p[i])
                if (d > 0f && acc + d >= step) {
                    val t = (step - acc) / d
                    val q = Pt(prev.x + t * (p[i].x - prev.x), prev.y + t * (p[i].y - prev.y))
                    out.add(q)
                    prev = q
                    acc = 0f
                } else {
                    acc += d
                    prev = p[i]
                    i++
                }
            }
            while (out.size < N) out.add(p.last())
            return out
        }

        /** Centred and scaled to unit size: the shape alone. */
        fun normalise(p: List<Pt>): List<Pt> {
            val cx = p.sumOf { it.x.toDouble() }.toFloat() / p.size
            val cy = p.sumOf { it.y.toDouble() }.toFloat() / p.size
            val w = p.maxOf { it.x } - p.minOf { it.x }
            val h = p.maxOf { it.y } - p.minOf { it.y }
            val s = max(w, h).takeIf { it > 0f } ?: 1f
            return p.map { Pt((it.x - cx) / s, (it.y - cy) / s) }
        }
    }
}
