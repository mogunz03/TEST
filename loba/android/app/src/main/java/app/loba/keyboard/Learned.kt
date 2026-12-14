package app.loba.keyboard

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * What the keyboard has learned about your typing: which word tends to come
 * after which. Only word pairs are kept, never whole messages, and the file
 * lives in the keyboard's private storage on this phone. Nothing here is
 * sent anywhere: the keyboard has no internet permission.
 *
 * Kept small on purpose: a few words per word, and a few thousand words
 * overall, so the file stays a few hundred kilobytes.
 */
class Learned private constructor(private val file: File) {

    /** Word → the words that came after it, with how often. */
    private val following = HashMap<String, HashMap<String, Int>>()
    /** Every word you've finished, with how often: your own vocabulary. */
    private val seen = HashMap<String, Int>()
    private var loaded = false
    private var changes = 0

    /** Read the file once. Safe to call again. */
    @Synchronized
    fun load() {
        if (loaded) return
        loaded = true
        runCatching {
            val all = JSONObject(file.readText())
            for (word in all.keys()) {
                val o = all.getJSONObject(word)
                if (word == SEEN_KEY) {
                    for (w in o.keys()) seen[w] = o.getInt(w)
                    continue
                }
                val counts = HashMap<String, Int>()
                for (next in o.keys()) counts[next] = o.getInt(next)
                following[word] = counts
            }
        }
    }

    /** Note that [next] was typed straight after [prev]. */
    @Synchronized
    fun record(prev: String, next: String) {
        if (!loaded) load()
        val counts = following.getOrPut(prev) { HashMap() }
        counts[next] = (counts[next] ?: 0) + 1
        if (counts.size > PER_WORD) {
            counts.minByOrNull { it.value }?.let { counts.remove(it.key) }
        }
        if (following.size > WORDS) {
            following.minByOrNull { e -> e.value.values.sum() }?.let { following.remove(it.key) }
        }
        changes++
    }

    /** Note that [word] was finished, for ranking your own words first. */
    @Synchronized
    fun recordWord(word: String) {
        if (!loaded) load()
        seen[word] = (seen[word] ?: 0) + 1
        if (seen.size > WORDS_SEEN) {
            seen.minByOrNull { it.value }?.let { seen.remove(it.key) }
        }
        changes++
    }

    /** How often you've finished [word]. */
    @Synchronized
    fun seen(word: String): Int = seen[word] ?: 0

    /** The most likely words after [prev], best first. */
    @Synchronized
    fun after(prev: String?, limit: Int): List<String> {
        if (prev == null) return emptyList()
        return following[prev]
            ?.entries
            ?.sortedByDescending { it.value }
            ?.map { it.key }
            ?.take(limit)
            ?: emptyList()
    }

    /** Write the file if anything changed since the last write. */
    @Synchronized
    fun save() {
        if (changes == 0) return
        runCatching {
            val all = JSONObject()
            for ((word, counts) in following) {
                val o = JSONObject()
                for ((next, n) in counts) o.put(next, n)
                all.put(word, o)
            }
            val vocab = JSONObject()
            for ((w, n) in seen) vocab.put(w, n)
            all.put(SEEN_KEY, vocab)
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(all.toString())
            tmp.renameTo(file)
            changes = 0
        }
    }

    /** Forget everything learned, here and on disk. */
    @Synchronized
    fun clear() {
        following.clear()
        seen.clear()
        changes = 0
        loaded = true
        file.delete()
    }

    companion object {
        private const val PER_WORD = 8
        private const val WORDS = 1500
        private const val WORDS_SEEN = 4000
        /** A reserved key in the file for the vocabulary counts. */
        private const val SEEN_KEY = "\u0000seen"

        @Volatile
        private var shared: Learned? = null

        /** The one store the keyboard and the setup screen share. */
        fun get(context: Context): Learned =
            shared ?: synchronized(this) {
                shared ?: Learned(File(context.applicationContext.filesDir, "learned-words.json"))
                    .also { shared = it }
            }
    }
}
