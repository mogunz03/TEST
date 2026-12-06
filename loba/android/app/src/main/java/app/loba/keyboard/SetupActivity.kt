package app.loba.keyboard

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Setup, in the order Android asks for it: turn the keyboard on, choose it,
 * allow the mic, pick languages. Each step shows whether it's done, and
 * the screen re-checks whenever you come back from Settings.
 */
class SetupActivity : Activity() {

    private lateinit var prefs: Prefs
    private val dp by lazy { resources.displayMetrics.density }
    private fun px(v: Float) = (v * dp).toInt()
    private fun color(id: Int) = getColor(id)

    private lateinit var content: LinearLayout
    /** Offline speech per language tag: installed, offered, or neither. */
    private var installed: Set<String> = emptySet()
    private var offered: Set<String> = emptySet()
    private var supportKnown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(20f), px(28f), px(20f), px(40f))
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(color(R.color.base))
            addView(content)
        })
    }

    override fun onResume() {
        super.onResume()
        render()
        checkOffline()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // The keyboard picker is a dialog over this screen, not a new screen.
        if (hasFocus) render()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        render()
    }

    // --- state -------------------------------------------------------------------

    private fun imm() = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager

    private fun enabled() = imm().enabledInputMethodList.any { it.packageName == packageName }

    private fun chosen() = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        ?.startsWith("$packageName/") == true

    private fun micAllowed() =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    /** Ask the on-device recogniser which languages it has (Android 13+). */
    private fun checkOffline() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)) return
        val r = SpeechRecognizer.createOnDeviceSpeechRecognizer(this)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        r.checkRecognitionSupport(intent, mainExecutor, object : RecognitionSupportCallback {
            override fun onSupportResult(support: RecognitionSupport) {
                installed = support.installedOnDeviceLanguages.toSet()
                offered = (support.supportedOnDeviceLanguages + support.pendingOnDeviceLanguages).toSet()
                supportKnown = true
                r.destroy()
                render()
            }

            override fun onError(error: Int) {
                r.destroy()
            }
        })
    }

    /** "fr-FR" is offline if the recogniser lists "fr-FR", or just "fr". */
    private fun matches(set: Set<String>, tag: String): Boolean {
        val base = tag.substringBefore('-')
        return set.any { it.equals(tag, ignoreCase = true) || it.equals(base, ignoreCase = true) }
    }

    // --- screen --------------------------------------------------------------------

    private fun render() {
        content.removeAllViews()
        content.addView(text(getString(R.string.setup_title), 26f, R.color.ink, bold = true))
        content.addView(text(getString(R.string.setup_lede), 15f, R.color.soft).also { pad(it, top = 8f) })

        step(1, getString(R.string.step_enable), getString(R.string.step_enable_note), enabled(),
            getString(R.string.step_enable_action)) {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
        step(2, getString(R.string.step_switch), getString(R.string.step_switch_note), chosen(),
            getString(R.string.step_switch_action), enabledToo = enabled()) {
            imm().showInputMethodPicker()
        }
        step(3, getString(R.string.step_mic), getString(R.string.step_mic_note), micAllowed(),
            getString(R.string.step_mic_action)) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
        languages()

        content.addView(text(getString(R.string.try_it), 13f, R.color.soft, bold = true).also { pad(it, top = 28f) })
        content.addView(EditText(this).apply {
            hint = getString(R.string.try_hint)
            setHintTextColor(color(R.color.faint))
            setTextColor(color(R.color.ink))
            textSize = 16f
            minLines = 3
            gravity = Gravity.TOP
            background = rounded(R.color.card, 12f, R.color.line)
            setPadding(px(14f), px(12f), px(14f), px(12f))
        }.also { pad(it, top = 8f) })
    }

    private fun step(
        n: Int,
        title: String,
        note: String,
        done: Boolean,
        action: String,
        enabledToo: Boolean = true,
        onAction: () -> Unit,
    ) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(R.color.card, 14f, R.color.line)
            setPadding(px(16f), px(14f), px(16f), px(14f))
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(text(if (done) "✓" else "$n", 14f, if (done) R.color.ok else R.color.soft, bold = true).apply {
            gravity = Gravity.CENTER
            background = rounded(R.color.raised, 12f)
        }, LinearLayout.LayoutParams(px(24f), px(24f)))
        head.addView(text(title, 16f, R.color.ink, bold = true).also { it.setPadding(px(12f), 0, 0, 0) })
        card.addView(head)
        card.addView(text(note, 13.5f, R.color.soft).also { pad(it, top = 6f) })
        if (!done) {
            card.addView(Button(this).apply {
                text = action
                isAllCaps = false
                isEnabled = enabledToo
                setTextColor(color(R.color.void_))
                textSize = 14f
                background = rounded(if (enabledToo) R.color.ink else R.color.line_strong, 9f)
                setOnClickListener { onAction() }
            }.also { pad(it, top = 12f) }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, px(40f)))
        }
        content.addView(card.also { pad(it, top = 14f) })
    }

    private fun languages() {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(R.color.card, 14f, R.color.line)
            setPadding(px(16f), px(14f), px(16f), px(10f))
        }
        card.addView(text("4   " + getString(R.string.step_langs), 16f, R.color.ink, bold = true))
        card.addView(text(getString(R.string.step_langs_note), 13.5f, R.color.soft).also { pad(it, top = 6f) })
        val chosen = prefs.languages
        for (lang in LANGS) {
            val on = lang.tag in chosen
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, px(10f), 0, px(10f))
                setOnClickListener {
                    val next = if (on) chosen - lang.tag else LANGS.map { it.tag }.filter { it in chosen || it == lang.tag }
                    if (next.isNotEmpty()) prefs.languages = next
                    render()
                }
            }
            row.addView(text(if (on) "●" else "○", 14f, if (on) R.color.steel else R.color.faint),
                LinearLayout.LayoutParams(px(24f), LinearLayout.LayoutParams.WRAP_CONTENT))
            row.addView(text(lang.name, 15f, if (on) R.color.ink else R.color.soft),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            if (on && supportKnown) {
                when {
                    matches(installed, lang.tag) -> row.addView(text(getString(R.string.offline_ok), 12.5f, R.color.ok))
                    matches(offered, lang.tag) -> row.addView(Button(this).apply {
                        text = getString(R.string.offline_get)
                        isAllCaps = false
                        textSize = 12.5f
                        setTextColor(color(R.color.ink))
                        background = rounded(R.color.raised, 8f, R.color.line_strong)
                        setOnClickListener {
                            Voice(this@SetupActivity, NoEvents).fetchModel(lang.tag)
                            text = getString(R.string.hold_on)
                            isEnabled = false
                        }
                    }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, px(34f)))
                    else -> row.addView(text(getString(R.string.offline_unknown), 12f, R.color.faint))
                }
            }
            card.addView(row)
        }
        content.addView(card.also { pad(it, top = 14f) })
    }

    private object NoEvents : Voice.Events {
        override fun onListening() {}
        override fun onPartial(text: String) {}
        override fun onFinal(text: String) {}
        override fun onProblem(message: String) {}
        override fun onIdle() {}
    }

    // --- bits ----------------------------------------------------------------------

    private fun text(s: String, size: Float, colorId: Int, bold: Boolean = false) = TextView(this).apply {
        text = s
        textSize = size
        setTextColor(color(colorId))
        if (bold) typeface = Typeface.DEFAULT_BOLD
        setLineSpacing(0f, 1.15f)
    }

    private fun pad(v: View, top: Float) {
        v.layoutParams = (v.layoutParams as? LinearLayout.LayoutParams
            ?: LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            .apply { topMargin = px(top) }
    }

    private fun rounded(fill: Int, radius: Float, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color(fill))
        cornerRadius = radius * dp
        if (stroke != null) setStroke(px(1f), color(stroke))
    }
}
