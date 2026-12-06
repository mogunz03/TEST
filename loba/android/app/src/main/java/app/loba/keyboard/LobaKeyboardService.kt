package app.loba.keyboard

import android.Manifest
import android.content.pm.PackageManager
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import java.util.concurrent.Executors

/**
 * The keyboard Android talks to.
 *
 * Typing goes straight into the field. The mic key listens on the phone and,
 * while you speak, shows the words on the strip above the keys; when you
 * stop (tap again, or pause), the text is typed in with a space before it
 * if needed and a capital at the start of a sentence.
 */
class LobaKeyboardService : InputMethodService(), KeyboardView.Keys, Voice.Events {

    private lateinit var prefs: Prefs
    private lateinit var voice: Voice
    private var view: KeyboardView? = null

    /** Glide decoders by language, loaded off the main thread on first use. */
    private val decoders = HashMap<String, Glide>()
    private val loader = Executors.newSingleThreadExecutor()
    /** The last glided word, so a suggestion can replace it. */
    private var lastGlide: String? = null

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        voice = Voice(this, this)
    }

    override fun onCreateInputView(): View {
        val v = KeyboardView(this, this)
        view = v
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
        loader.execute {
            val words = assets.open("words_$list.txt").bufferedReader().useLines { lines ->
                lines.mapNotNull { line ->
                    val sp = line.lastIndexOf(' ')
                    if (sp <= 0) null else line.substring(0, sp) to (line.substring(sp + 1).toLongOrNull() ?: 1L)
                }.toList()
            }
            val g = Glide(words, Glide.QWERTY)
            view?.post { decoders[list] = g }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        applyLanguage(langOf(prefs.current))
        view?.setEnterIcon(enterIcon(info))
        lastGlide = null
        view?.setStatus("")
        updateShift()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        if (voice.active) voice.cancel()
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        voice.release()
        loader.shutdownNow()
        super.onDestroy()
    }

    // --- keys -------------------------------------------------------------------

    override fun text(s: String) {
        currentInputConnection?.commitText(s, 1)
        lastGlide = null
        updateShift()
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
        view?.showSuggestions(words)
        updateShift()
    }

    override fun pickSuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val last = lastGlide ?: return
        val before = ic.getTextBeforeCursor(last.length, 0)?.toString()
        if (before == last) {
            ic.deleteSurroundingText(last.length, 0)
            ic.commitText(word, 1)
            lastGlide = word
        }
    }

    override fun delete() {
        val ic = currentInputConnection ?: return
        if (ic.getSelectedText(0)?.isNotEmpty() == true) ic.commitText("", 1)
        else ic.deleteSurroundingText(1, 0)
        updateShift()
    }

    override fun space() {
        view?.showSuggestions(emptyList())
        text(" ")
    }

    override fun enter() {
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
