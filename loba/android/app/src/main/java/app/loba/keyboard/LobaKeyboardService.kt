package app.loba.keyboard

import android.Manifest
import android.content.pm.PackageManager
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo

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

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        voice = Voice(this, this)
    }

    override fun onCreateInputView(): View {
        val v = KeyboardView(this, this)
        view = v
        v.setLanguage(langOf(prefs.current))
        return v
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        view?.setLanguage(langOf(prefs.current))
        view?.setEnterLabel(enterLabel(info))
        view?.setStatus("")
        updateShift()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        if (voice.active) voice.cancel()
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        voice.release()
        super.onDestroy()
    }

    // --- keys -------------------------------------------------------------------

    override fun text(s: String) {
        currentInputConnection?.commitText(s, 1)
        updateShift()
    }

    override fun delete() {
        val ic = currentInputConnection ?: return
        if (ic.getSelectedText(0)?.isNotEmpty() == true) ic.commitText("", 1)
        else ic.deleteSurroundingText(1, 0)
        updateShift()
    }

    override fun space() = text(" ")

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
        view?.setLanguage(next)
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

    private fun enterLabel(info: EditorInfo?): String =
        when ((info?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION) {
            EditorInfo.IME_ACTION_SEARCH -> "⌕"
            EditorInfo.IME_ACTION_SEND -> "➤"
            EditorInfo.IME_ACTION_GO -> "→"
            EditorInfo.IME_ACTION_NEXT -> "⇥"
            EditorInfo.IME_ACTION_DONE -> "✓"
            else -> "↵"
        }
}
