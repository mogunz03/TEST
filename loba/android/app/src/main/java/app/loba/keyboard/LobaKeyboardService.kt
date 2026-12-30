package app.loba.keyboard

import android.Manifest
import android.content.pm.PackageManager
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import java.util.concurrent.Executors

/**
 * The keyboard Android talks to.
 *
 * Typing goes straight into the field, with suggestions on the strip as a
 * word is typed and a correction applied on space for clear typos (delete
 * right after undoes it). The mic key listens on the phone and shows the
 * words as you speak; when you stop, the text is typed in, spaced and
 * capitalised to fit.
 */
class LobaKeyboardService : InputMethodService(), KeyboardView.Keys, Voice.Events {

    private lateinit var prefs: Prefs
    private lateinit var voice: Voice
    private var view: KeyboardView? = null

    /** Words and glide decoders by language, loaded off the main thread on first use. */
    private val decoders = HashMap<String, Glide>()
    private val lexicons = HashMap<String, Lexicon>()
    /** The correction space would apply to the word being typed. */
    private var pendingCorrection: String? = null
    /** (what was typed, what it became) right after an autocorrect, for undo. */
    private var autocorrected: Pair<String, String>? = null
    private val loader = Executors.newSingleThreadExecutor()

    /**
     * Run [task] in the background. If the keyboard is already closing, the
     * worker has stopped and the task is dropped: it must never crash the service.
     */
    private fun background(task: () -> Unit) {
        try {
            loader.execute(task)
        } catch (e: java.util.concurrent.RejectedExecutionException) {
            // The keyboard is closing. Nothing to do.
        }
    }
    /** The last glided word, so a suggestion can replace it. */
    private var lastGlide: String? = null

    /** What the keyboard learns from your typing (word pairs, on this phone only). */
    private val learned by lazy { Learned.get(this) }
    /** The word finished just before the current one, lowercased; null at the start or after punctuation. */
    private var previousWord: String? = null
    /** False in password and email fields: nothing typed there is learned. */
    private var learning = false
    private var commitsSinceSave = 0

    /** Recent copies, newest first. In memory only: nothing about them is written to disk. */
    private val clips = ArrayDeque<String>()
    private val clipManager by lazy { getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager }
    private val clipListener = android.content.ClipboardManager.OnPrimaryClipChangedListener { readClip() }

    private fun readClip() {
        val t = clipManager.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)
            ?.coerceToText(this)?.toString()?.trim()
        if (t.isNullOrEmpty()) return
        clips.remove(t)
        clips.addFirst(t)
        while (clips.size > 12) clips.removeLast()
        view?.setClips(clips.toList())
    }

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        voice = Voice(this, this)
        clipManager.addPrimaryClipChangedListener(clipListener)
        background { learned.load() }
    }

    override fun onCreateInputView(): View {
        val v = KeyboardView(this, this)
        view = v
        v.applySettings(prefs.emojiBar, prefs.numberRow, prefs.glass)
        applyLanguage(langOf(prefs.current))
        return v
    }

    private fun applyLanguage(lang: Lang) {
        view?.setLanguage(lang)
        val list = wordList(lang.tag)
        view?.glideEnabled = list != null
        if (list != null) warm(list)
    }

    /** Which bundled word list a language glides with, if any. */
    private fun wordList(tag: String): String? = when (tag.substringBefore('-')) {
        "en" -> "en"
        "fr" -> "fr"
        else -> null
    }

    private fun warm(list: String) {
        if (decoders.containsKey(list)) return
        background {
            val words = assets.open("words_$list.txt").bufferedReader().useLines { lines ->
                lines.mapNotNull { line ->
                    val sp = line.lastIndexOf(' ')
                    if (sp <= 0) null else line.substring(0, sp) to (line.substring(sp + 1).toLongOrNull() ?: 1L)
                }.toList()
            }
            val g = Glide(words, Glide.QWERTY)
            val lex = Lexicon(words)
            view?.post {
                decoders[list] = g
                lexicons[list] = lex
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        applyLanguage(langOf(prefs.current))
        view?.setEnterIcon(enterIcon(info))
        view?.setHaptics(prefs.haptics)
        view?.applySettings(prefs.emojiBar, prefs.numberRow, prefs.glass)
        readClip()
        lastGlide = null
        pendingCorrection = null
        autocorrected = null
        learning = !isSensitive(info)
        previousWord = null
        view?.setStatus("")
        showNext()
        updateShift()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        if (voice.active) voice.cancel()
        background { learned.save() }
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        voice.release()
        clipManager.removePrimaryClipChangedListener(clipListener)
        // Save what was learned while the worker can still run, then stop it.
        loader.execute { learned.save() }
        loader.shutdown()
        super.onDestroy()
    }

    // --- keys -------------------------------------------------------------------

    override fun clipboard(action: Int) {
        currentInputConnection?.performContextMenuAction(action)
    }

    override fun text(s: String) {
        currentInputConnection?.commitText(s, 1)
        lastGlide = null
        autocorrected = null
        val letter = s.length == 1 && s[0].isLetter()
        val inWord = letter || s == "'"
        if (!inWord) previousWord = null
        if (inWord) suggest() else showNext()
        updateShift()
    }

    /**
     * Remember a finished word, and learn that it followed the one before.
     * Only plain words count: numbers, symbols and mixed text break the chain.
     */
    private fun commitWord(raw: String) {
        val w = raw.lowercase()
        if (w.isEmpty() || !w.all { it.isLetter() || it == '\'' }) {
            previousWord = null
            return
        }
        val before = previousWord
        if (learning) {
            if (before != null) learned.record(before, w)
            learned.recordWord(w)
        }
        previousWord = w
        if (learning && ++commitsSinceSave >= 10) {
            commitsSinceSave = 0
            background { learned.save() }
        }
    }

    /** Next-word guesses for the cursor after a space: what you usually type next, then common words. */
    private fun showNext() {
        val learnedNext = if (learning) learned.after(previousWord, 3) else emptyList()
        val common = lexicon()?.top(5).orEmpty()
        val words = (learnedNext + common).distinct().take(3)
        if (words.isEmpty()) clearSuggestions() else view?.showSuggestions(words + List(3 - words.size) { "" }, bold = -1)
    }

    /** Password, PIN and email fields: the keyboard learns nothing there. */
    private fun isSensitive(info: EditorInfo?): Boolean {
        val type = info?.inputType ?: return false
        if ((type and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_NUMBER) {
            return (type and InputType.TYPE_MASK_VARIATION) == InputType.TYPE_NUMBER_VARIATION_PASSWORD
        }
        if ((type and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false
        return when (type and InputType.TYPE_MASK_VARIATION) {
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS -> true
            else -> false
        }
    }

    // --- suggestions while typing -------------------------------------------------

    private fun lexicon(): Lexicon? = wordList(prefs.current)?.let { lexicons[it] }

    /** The word the cursor is at the end of ("hel" in "say hel|"). */
    private fun currentWord(): String {
        val before = currentInputConnection?.getTextBeforeCursor(48, 0)?.toString().orEmpty()
        var i = before.length
        while (i > 0 && (before[i - 1].isLetter() || before[i - 1] == '\'')) i--
        return before.substring(i)
    }

    private fun clearSuggestions() {
        pendingCorrection = null
        view?.showSuggestions(emptyList())
    }

    /**
     * Up to three words for the strip. A clear typo puts its correction
     * first, in bold: that's what space will type. Otherwise the most
     * common completions, none bold, so space keeps exactly what was typed.
     */
    private fun suggest() {
        val lex = lexicon()
        val word = currentWord()
        if (lex == null || word.isEmpty()) {
            showNext()
            return
        }
        val upper = word[0].isUpperCase()
        fun cased(w: String) = if (upper) w.replaceFirstChar { it.uppercaseChar() } else w
        // "tres" → "très": a known word typed without its accents.
        val accented = lex.spelling(word)?.takeIf { it != word.lowercase() }
        val correction = accented ?: if (word.length >= 3) lex.correct(word) else null
        // Your own words first, then the library's most common ones.
        val completions = lex.complete(word, 8)
            .filter { !it.equals(word, ignoreCase = true) }
            .sortedByDescending { learned.seen(it) }
        // The middle slot is the word space will type: the correction if there
        // is one, otherwise what you typed. The others flank it.
        val centre = cased(correction ?: word)
        val others = (listOf(word) + completions)
            .map(::cased)
            .filter { !it.equals(centre, ignoreCase = true) }
            .distinct()
            .take(2)
        pendingCorrection = correction?.let(::cased)
        view?.showSuggestions(listOf(others.getOrElse(0) { "" }, centre, others.getOrElse(1) { "" }), bold = 1)
    }

    /** Swap the word being typed for [word]. */
    private fun replaceCurrentWord(word: String, thenSpace: Boolean) {
        val ic = currentInputConnection ?: return
        val typed = currentWord()
        ic.beginBatchEdit()
        if (typed.isNotEmpty()) ic.deleteSurroundingText(typed.length, 0)
        ic.commitText(word + if (thenSpace) " " else "", 1)
        ic.endBatchEdit()
    }

    /** Delete back to the start of the previous word (and the space before it). */
    override fun deleteWord() {
        val ic = currentInputConnection ?: return
        if (ic.getSelectedText(0)?.isNotEmpty() == true) {
            ic.commitText("", 1)
            return
        }
        val before = ic.getTextBeforeCursor(64, 0)?.toString().orEmpty()
        if (before.isEmpty()) return
        var i = before.length
        while (i > 0 && before[i - 1].isWhitespace()) i--
        while (i > 0 && !before[i - 1].isWhitespace()) i--
        ic.deleteSurroundingText(before.length - i, 0)
        lastGlide = null
        updateShift()
    }

    /** Space-bar slide: one character per step, left or right. */
    override fun moveCursor(by: Int) {
        val ic = currentInputConnection ?: return
        val code = if (by < 0) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        repeat(kotlin.math.abs(by)) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }
    }

    override fun glide(path: List<Glide.Pt>, capitalise: Boolean) {
        val list = wordList(prefs.current) ?: return
        val decoder = decoders[list]
        if (decoder == null) {
            view?.setStatus(getString(R.string.hold_on))
            warm(list)
            return
        }
        val guesses = decoder.decode(path, 3)
        if (guesses.isEmpty()) return
        val words = guesses.map { if (capitalise) it.replaceFirstChar { c -> c.uppercaseChar() } else it }
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(1, 0)?.toString().orEmpty()
        val space = if (before.isNotEmpty() && !before.last().isWhitespace() && before.last() !in "([{\"'") " " else ""
        ic.commitText(space + words[0], 1)
        lastGlide = words[0]
        pendingCorrection = null
        autocorrected = null
        commitWord(words[0])
        // Centre slot: the guess now in the text. The others flank it.
        val slots = listOf(words.getOrElse(1) { "" }, words[0], words.getOrElse(2) { "" })
        view?.showSuggestions(slots, bold = 1)
        updateShift()
    }

    override fun pickSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val last = lastGlide
        if (last != null) {
            // A glide alternative: swap the glided word.
            val before = ic.getTextBeforeCursor(last.length, 0)?.toString()
            if (before == last) {
                ic.deleteSurroundingText(last.length, 0)
                ic.commitText(word, 1)
                lastGlide = word
            }
        } else {
            // A completion or correction: finish the word, then a space.
            replaceCurrentWord(word, thenSpace = true)
            autocorrected = null
            commitWord(word)
        }
        if (last == null) showNext() else clearSuggestions()
        updateShift()
    }

    override fun delete() {
        val ic = currentInputConnection ?: return
        // Delete straight after an autocorrect puts back what was typed.
        autocorrected?.let { (typed, fixed) ->
            autocorrected = null
            val tail = "$fixed "
            if (ic.getTextBeforeCursor(tail.length, 0)?.toString() == tail) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(tail.length, 0)
                ic.commitText(typed, 1)
                ic.endBatchEdit()
                suggest()
                return
            }
        }
        if (ic.getSelectedText(0)?.isNotEmpty() == true) ic.commitText("", 1)
        else ic.deleteSurroundingText(1, 0)
        lastGlide = null
        suggest()
        updateShift()
    }

    override fun space() {
        val fix = pendingCorrection
        val typed = currentWord()
        val corrected = fix != null && typed.isNotEmpty() && lastGlide == null
        if (corrected) {
            replaceCurrentWord(fix!!, thenSpace = true)
            autocorrected = typed to fix
        } else {
            currentInputConnection?.commitText(" ", 1)
            autocorrected = null
        }
        // A glided word was learned when it was glided; don't count it twice.
        if (typed.isNotEmpty() && lastGlide == null) commitWord(if (corrected) fix!! else typed)
        lastGlide = null
        showNext()
        updateShift()
    }

    override fun enter() {
        previousWord = null
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val action = (info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val multiLine = ((info?.inputType ?: 0) and android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0
        if (!multiLine && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
            ic.performEditorAction(action)
        } else {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
        updateShift()
    }

    override fun language() {
        if (voice.active) voice.cancel()
        val next = langOf(prefs.nextLanguage())
        applyLanguage(next)
        view?.setStatus(next.name)
    }

    override fun nextKeyboard() {
        if (voice.active) voice.cancel()
        if (!switchToNextInputMethod(false)) {
            (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
                .showInputMethodPicker()
        }
    }

    override fun mic() {
        if (voice.active) {
            voice.stop()
            view?.setStatus(getString(R.string.hold_on))
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            view?.setStatus(getString(R.string.no_mic))
            return
        }
        view?.setStatus(getString(R.string.listening))
        voice.start(prefs.current)
    }

    // --- voice ------------------------------------------------------------------

    override fun onListening() {
        view?.setListening(true)
        view?.setStatus(getString(R.string.listening))
    }

    override fun onLevel(level: Float) {
        view?.setLevel(level)
    }

    override fun onPartial(text: String) {
        view?.setStatus(text)
    }

    override fun onFinal(text: String) {
        view?.setStatus("")
        insertSpoken(text)
    }

    override fun onProblem(message: String) {
        view?.setStatus(message)
    }

    override fun onIdle() {
        view?.setListening(false)
    }

    /** Type what was said, fitted to what's already in the field. */
    private fun insertSpoken(raw: String) {
        val ic = currentInputConnection ?: return
        val before = ic.getTextBeforeCursor(3, 0)?.toString().orEmpty()
        var text = raw.trim()
        if (text.isEmpty()) return
        if (startsSentence(before)) text = text.replaceFirstChar { it.uppercaseChar() }
        val needsSpace = before.isNotEmpty() && !before.last().isWhitespace() &&
            text.first().isLetterOrDigit() && !isCjk(before.last()) && !isCjk(text.first())
        ic.commitText((if (needsSpace) " " else "") + text, 1)
        updateShift()
    }

    // --- helpers ----------------------------------------------------------------

    private fun startsSentence(before: String): Boolean {
        val t = before.trimEnd()
        return t.isEmpty() || t.last() in ".!?。！？\n"
    }

    private fun isCjk(c: Char): Boolean = Character.UnicodeScript.of(c.code) in setOf(
        Character.UnicodeScript.HAN,
        Character.UnicodeScript.HIRAGANA,
        Character.UnicodeScript.KATAKANA,
        Character.UnicodeScript.HANGUL,
    )

    private fun updateShift() {
        val info = currentInputEditorInfo
        val cls = (info?.inputType ?: 0) and android.text.InputType.TYPE_MASK_CLASS
        if (cls != android.text.InputType.TYPE_CLASS_TEXT) {
            view?.autoShift(false)
            return
        }
        val before = currentInputConnection?.getTextBeforeCursor(3, 0)?.toString().orEmpty()
        view?.autoShift(startsSentence(before))
    }

    private fun enterIcon(info: EditorInfo?): Int =
        when ((info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> R.drawable.ic_search
            EditorInfo.IME_ACTION_SEND -> R.drawable.ic_send
            EditorInfo.IME_ACTION_GO -> R.drawable.ic_go
            EditorInfo.IME_ACTION_NEXT -> R.drawable.ic_next
            EditorInfo.IME_ACTION_DONE -> R.drawable.ic_done
            else -> R.drawable.ic_enter
        }

    /** Never take over the whole screen (Android does in landscape by default). */
    override fun onEvaluateFullscreenMode(): Boolean = false
}
