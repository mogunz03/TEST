package app.loba.keyboard

/**
 * A language's words and how common each is: the shared base for glide,
 * suggestions while typing, and autocorrect.
 *
 * Words are matched on their base letters ("tres" finds "très"), so a
 * French word can be typed without its accents and still be suggested
 * with them.
 */
class Lexicon(val words: List<Pair<String, Long>>) {

    /** Base letters → the most common word spelled that way. */
    private val byBase = HashMap<String, Pair<String, Long>>(words.size * 2)

    /** Sorted base keys, for prefix lookups. */
    private val sortedKeys: Array<String>
    private val sortedWords: Array<String>
    private val sortedFreqs: LongArray

    init {
        for ((w, f) in words) {
            val k = Glide.baseLetters(w)
            val old = byBase[k]
            if (old == null || old.second < f) byBase[k] = w to f
        }
        val entries = byBase.entries.sortedBy { it.key }
        sortedKeys = Array(entries.size) { entries[it].key }
        sortedWords = Array(entries.size) { entries[it].value.first }
        sortedFreqs = LongArray(entries.size) { entries[it].value.second }
    }

    /** The most common words, best first: the fallback for a next-word guess. */
    private val ranked: List<String> by lazy {
        sortedWords.indices.sortedByDescending { sortedFreqs[it] }.map { sortedWords[it] }
    }

    fun top(limit: Int): List<String> = ranked.take(limit)

    fun contains(typed: String): Boolean = byBase.containsKey(Glide.baseLetters(typed))

    /** The dictionary spelling of a typed word ("tres" → "très"), if any. */
    fun spelling(typed: String): String? = byBase[Glide.baseLetters(typed)]?.first

    /** Most common words starting with [prefix], best first. */
    fun complete(prefix: String, limit: Int = 3): List<String> {
        val p = Glide.baseLetters(prefix)
        if (p.isEmpty()) return emptyList()
        var lo = 0
        var hi = sortedKeys.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (sortedKeys[mid] < p) lo = mid + 1 else hi = mid
        }
        val found = ArrayList<Int>()
        var i = lo
        // Bounded scan: the range for a one-letter prefix can be thousands long.
        while (i < sortedKeys.size && sortedKeys[i].startsWith(p) && found.size < 4000) {
            found.add(i)
            i++
        }
        return found.sortedByDescending { sortedFreqs[it] }.take(limit).map { sortedWords[it] }
    }

    /**
     * The likely intended word for a typo one edit away (a key swapped for
     * a neighbour, a letter missing, extra or swapped round). Null when the
     * typed word is a word, or nothing close is clearly more likely.
     */
    fun correct(typed: String): String? {
        val t = Glide.baseLetters(typed)
        if (t.length < 2 || byBase.containsKey(t) || !t.all { it in 'a'..'z' }) return null
        var best: Pair<String, Double>? = null
        fun consider(k: String, weight: Double) {
            val hit = byBase[k] ?: return
            val score = Math.log(hit.second.toDouble()) + weight
            if (best == null || score > best!!.second) best = hit.first to score
        }
        for (i in t.indices) {
            // A neighbouring key hit instead: the most common slip on a phone.
            for (c in NEIGHBOURS[t[i]].orEmpty()) consider(t.substring(0, i) + c + t.substring(i + 1), 1.0)
            consider(t.substring(0, i) + t.substring(i + 1), 0.0) // extra letter
            if (i + 1 < t.length) {
                consider(t.substring(0, i) + t[i + 1] + t[i] + t.substring(i + 2), 0.5) // swapped
            }
        }
        for (i in 0..t.length) {
            for (c in 'a'..'z') consider(t.substring(0, i) + c + t.substring(i), -0.5) // missing letter
        }
        return best?.first
    }

    companion object {
        /** Keys next to each key on QWERTY. */
        val NEIGHBOURS: Map<Char, String> = run {
            val out = HashMap<Char, String>()
            for (c in 'a'..'z') {
                val (x, y) = Glide.QWERTY[c] ?: continue
                out[c] = ('a'..'z').filter { o ->
                    if (o == c) return@filter false
                    val (ox, oy) = Glide.QWERTY[o] ?: return@filter false
                    kotlin.math.abs(ox - x) <= 1.1f && kotlin.math.abs(oy - y) <= Glide.ROW * 1.1f
                }.joinToString("")
            }
            out
        }
    }
}
