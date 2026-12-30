package app.loba.keyboard

import android.Manifest
import android.animation.ValueAnimator
import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.animation.LayoutTransition
import android.content.res.ColorStateList
import android.graphics.drawable.RippleDrawable
import android.app.Activity
import android.content.Context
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
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.animation.doOnEnd

/**
 * Setup, in the order Android asks for it: turn the keyboard on, choose it,
 * allow the mic, pick languages. Each step says whether it's done, and the
 * screen re-checks whenever you come back from Settings.
 *
 * Built in the Mac app's style: one column of cards on cold black, quiet
 * text, one clear action per card. It keeps clear of the status and
 * navigation bars, which Android 15 otherwise draws over.
 */
class SetupActivity : Activity() {

    private lateinit var prefs: Prefs
    private val dp by lazy { resources.displayMetrics.density }
    private fun px(v: Float) = (v * dp).toInt()
    private fun color(id: Int) = getColor(id)

    private lateinit var scroll: ScrollView
    private lateinit var content: LinearLayout
    private var installed: Set<String> = emptySet()
    private var offered: Set<String> = emptySet()
    private var supportKnown = false
    private val fetching = HashSet<String>()
    /** This visit's sponsor card, kept so a re-render doesn't restart it. */
    private var sponsorView: View? = null
    private val main = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(20f), px(20f), px(20f), px(24f))
        }
        scroll = ScrollView(this).apply {
            setBackgroundColor(color(R.color.base))
            clipToPadding = false
            addView(content)
            // Make room for the status and navigation bars (edge to edge).
            setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
        setContentView(scroll)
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

    /** Sections open right now, by key, so a re-render keeps them open. */
    private val opened = HashSet<String>()
    /** While true, the builders draw flat inside a section, not as separate cards. */
    private var flatCards = false

    private fun render() {
        content.removeAllViews()

        // Title first and large, like a settings screen: the name, nothing more.
        content.addView(
            ImageView(this).apply {
                setImageResource(R.drawable.ic_launcher_foreground)
                background = rounded(R.color.void_, 14f, R.color.line)
                setPadding(px(6f), px(6f), px(6f), px(6f))
            },
            LinearLayout.LayoutParams(px(48f), px(48f)),
        )
        content.addView(text(getString(R.string.settings_title), 32f, R.color.ink, bold = true), lp(top = 14f))

        val steps = listOf(enabled(), chosen(), micAllowed())
        group {
            row(
                R.drawable.ic_keyboard, getString(R.string.step_enable),
                if (steps[0]) getString(R.string.row_on) else getString(R.string.step_enable_note),
                if (steps[0]) R.drawable.ic_done else R.drawable.ic_chevron,
            ) { startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)) }
            row(
                R.drawable.ic_keyboard, getString(R.string.step_switch),
                if (steps[1]) getString(R.string.row_on) else getString(R.string.step_switch_note),
                if (steps[1]) R.drawable.ic_done else R.drawable.ic_chevron,
            ) { if (steps[0]) imm().showInputMethodPicker() }
            row(
                R.drawable.ic_mic, getString(R.string.step_mic),
                if (steps[2]) getString(R.string.row_on) else getString(R.string.step_mic_note),
                if (steps[2]) R.drawable.ic_done else R.drawable.ic_chevron,
            ) { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) }
        }

        group {
            section("languages", R.drawable.ic_globe, getString(R.string.row_languages),
                prefs.languages.joinToString(", ") { langOf(it).name }) { languages() }
            section("vibration", R.drawable.ic_vibrate, getString(R.string.row_vibration),
                if (prefs.haptics == 0) getString(R.string.look_off) else getString(R.string.row_level, prefs.haptics)) { vibration() }
            section("look", R.drawable.ic_palette, getString(R.string.row_look), getString(R.string.row_look_note)) { looks() }
        }

        group {
            section("learning", R.drawable.ic_book, getString(R.string.row_learning), getString(R.string.row_learning_note)) { learning() }
            section("tips", R.drawable.ic_tune, getString(R.string.row_tips), getString(R.string.row_tips_note)) { tips() }
        }

        sponsor()

        content.addView(text(getString(R.string.try_it), 13f, R.color.faint, bold = true), lp(top = 26f))
        content.addView(EditText(this).apply {
            hint = getString(R.string.try_hint)
            setHintTextColor(color(R.color.faint))
            setTextColor(color(R.color.ink))
            textSize = 16f
            minLines = 3
            gravity = Gravity.TOP
            background = rounded(R.color.card, 20f, R.color.line)
            setPadding(px(16f), px(14f), px(16f), px(14f))
        }, lp(top = 8f))

        content.addView(text(getString(R.string.credits), 11.5f, R.color.faint), lp(top = 26f))
    }

    /** One grouped block of rows on a single surface, like Gboard's settings groups. */
    private fun group(build: LinearLayout.() -> Unit) {
        val g = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(R.color.card, 20f, R.color.line)
            clipToOutline = true
            layoutTransition = LayoutTransition()
        }
        g.build()
        content.addView(g, lp(top = 16f))
    }

    /** A row: icon, title, one line of what it is, and an optional trailing icon. Returns the trailing icon. */
    private fun LinearLayout.row(icon: Int, title: String, subtitle: String?, trailing: Int?, onTap: () -> Unit): ImageView? {
        var end: ImageView? = null
        addView(
            LinearLayout(this@SetupActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(px(18f), px(16f), px(18f), px(16f))
                // The press ripple shows the row is a control, before anything happens.
                foreground = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, null)
                setOnClickListener { onTap() }
                addView(
                    ImageView(this@SetupActivity).apply {
                        setImageResource(icon)
                        imageTintList = ColorStateList.valueOf(color(R.color.soft))
                    },
                    LinearLayout.LayoutParams(px(24f), px(24f)).apply { marginEnd = px(18f) },
                )
                addView(
                    LinearLayout(this@SetupActivity).apply {
                        orientation = LinearLayout.VERTICAL
                        addView(text(title, 16f, R.color.ink))
                        if (subtitle != null) addView(text(subtitle, 13f, R.color.soft), lp(top = 2f))
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
                )
                if (trailing != null) {
                    val chev = ImageView(this@SetupActivity).apply {
                        setImageResource(trailing)
                        imageTintList = ColorStateList.valueOf(color(R.color.faint))
                    }
                    addView(chev, LinearLayout.LayoutParams(px(20f), px(20f)))
                    end = chev
                }
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT),
        )
        return end
    }

    /**
     * A row that opens its detail in place. The chevron turns to show it is open,
     * and the group's layout transition animates the detail in and out.
     */
    private fun LinearLayout.section(key: String, icon: Int, title: String, subtitle: String, build: () -> Unit) {
        val detail = LinearLayout(this@SetupActivity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(4f), 0, px(4f), px(10f))
            visibility = if (key in opened) View.VISIBLE else View.GONE
        }
        var chevron: ImageView? = null
        chevron = row(icon, title, subtitle, R.drawable.ic_chevron) {
            val nowOpen = key !in opened
            if (nowOpen) opened.add(key) else opened.remove(key)
            detail.visibility = if (nowOpen) View.VISIBLE else View.GONE
            chevron?.animate()?.rotation(if (nowOpen) 90f else 0f)?.setDuration(180L)?.start()
        }
        chevron?.rotation = if (key in opened) 90f else 0f

        // The existing controls draw into the detail, flat inside the section.
        val outer = content
        content = detail
        flatCards = true
        build()
        flatCards = false
        content = outer
        addView(detail, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        if (flatCards) {
            setPadding(px(14f), px(6f), px(14f), px(6f))
        } else {
            background = rounded(R.color.card, 16f, R.color.line)
            setPadding(px(18f), px(16f), px(18f), px(16f))
        }
    }

    private fun languages() {
        val c = card()
        c.addView(text(getString(R.string.step_langs), 16f, R.color.ink, bold = true))
        c.addView(text(getString(R.string.step_langs_note), 13.5f, R.color.soft), lp(top = 8f))

        val chosen = prefs.languages
        val chips = Flow(this, px(8f))
        for (lang in LANGS) {
            val on = lang.tag in chosen
            chips.addView(text(lang.name, 14f, if (on) R.color.ink else R.color.soft).apply {
                gravity = Gravity.CENTER
                setPadding(px(14f), px(8f), px(14f), px(8f))
                background = rounded(if (on) R.color.raised else R.color.card, 18f, if (on) R.color.steel else R.color.line_strong)
                setOnClickListener {
                    val next = if (on) chosen - lang.tag
                    else LANGS.map { it.tag }.filter { it in chosen || it == lang.tag }
                    if (next.isNotEmpty()) prefs.languages = next
                    render()
                }
            })
        }
        c.addView(chips, lp(top = 14f))

        // Offline speech, per chosen language.
        if (supportKnown) {
            for (tag in chosen) {
                val lang = langOf(tag)
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                row.addView(text(lang.name, 13.5f, R.color.soft), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                when {
                    matches(installed, tag) -> row.addView(text("● " + getString(R.string.offline_ok), 12.5f, R.color.ok))
                    tag in fetching -> row.addView(text(getString(R.string.hold_on), 12.5f, R.color.soft))
                    matches(offered, tag) -> row.addView(pill(getString(R.string.offline_get), primary = false, enabled = true) {
                        fetching.add(tag)
                        Voice(this, NoEvents).fetchModel(tag)
                        render()
                    })
                    else -> row.addView(text(getString(R.string.offline_unknown), 12f, R.color.faint))
                }
                c.addView(row, lp(top = 12f))
            }
        }
        content.addView(c, lp(top = 12f))
    }

    /** Off, then 1 to 5. Each pick buzzes once at that strength. */
    private fun vibration() {
        val c = card()
        c.addView(text(getString(R.string.vibe_title), 16f, R.color.ink, bold = true))
        c.addView(text(getString(R.string.vibe_note), 13.5f, R.color.soft), lp(top = 8f))
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(R.color.void_, 20f, R.color.line)
            setPadding(px(4f), px(4f), px(4f), px(4f))
        }
        for (n in 0..5) {
            val on = prefs.haptics == n
            row.addView(text(if (n == 0) getString(R.string.vibe_off) else n.toString(), 14f, if (on) R.color.void_ else R.color.soft, bold = on).apply {
                gravity = Gravity.CENTER
                setPadding(0, px(9f), 0, px(9f))
                background = if (on) rounded(R.color.ink, 16f) else null
                setOnClickListener {
                    prefs.haptics = n
                    Haptics(this@SetupActivity).apply { level = n }.tap()
                    render()
                }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        c.addView(row, lp(top = 14f))
        c.addView(
            pill(getString(R.string.vibe_try), primary = false, enabled = prefs.haptics > 0) {
                // Four taps in a row, like typing a short word, at the chosen strength.
                val h = Haptics(this@SetupActivity).apply { level = prefs.haptics }
                val main = android.os.Handler(android.os.Looper.getMainLooper())
                for (i in 0 until 4) main.postDelayed({ h.tap() }, i * 140L)
            },
            lp(top = 12f, wrap = true),
        )
        c.addView(text(getString(R.string.vibe_samsung), 12.5f, R.color.faint), lp(top = 10f))
        content.addView(c, lp(top = 12f))
    }

    /** The emoji bar, the digit row, and whether the board is opaque or glass. */
    private fun looks() {
        val c = card()
        c.addView(text(getString(R.string.look_title), 16f, R.color.ink, bold = true))
        c.addView(text(getString(R.string.look_note), 13.5f, R.color.soft), lp(top = 8f))
        c.addView(
            pill(getString(R.string.look_emoji).format(onOff(prefs.emojiBar)), primary = prefs.emojiBar, enabled = true) {
                prefs.emojiBar = !prefs.emojiBar
                render()
            },
            lp(top = 14f, wrap = true),
        )
        c.addView(
            pill(getString(R.string.look_number).format(onOff(prefs.numberRow)), primary = prefs.numberRow, enabled = true) {
                prefs.numberRow = !prefs.numberRow
                render()
            },
            lp(top = 10f, wrap = true),
        )
        val glass = prefs.glass
        c.addView(
            pill(
                getString(R.string.look_background).format(getString(if (glass) R.string.look_glass else R.string.look_opaque)),
                primary = glass,
                enabled = true,
            ) {
                prefs.glass = !prefs.glass
                render()
            },
            lp(top = 10f, wrap = true),
        )
        content.addView(c, lp(top = 12f))
    }

    private fun onOff(on: Boolean) = getString(if (on) R.string.look_on else R.string.look_off)

    /** What the keyboard keeps about your typing, and how to clear it. */
    private fun learning() {
        val c = card()
        c.addView(text(getString(R.string.learn_title), 16f, R.color.ink, bold = true))
        c.addView(text(getString(R.string.learn_note), 13.5f, R.color.soft), lp(top = 8f))
        c.addView(
            pill(getString(R.string.learn_forget), primary = false, enabled = true) {
                Learned.get(this).clear()
                toastForgotten = true
                render()
            },
            lp(top = 14f, wrap = true),
        )
        if (toastForgotten) {
            c.addView(text(getString(R.string.learn_forgotten), 12.5f, R.color.ok), lp(top = 10f))
            toastForgotten = false
        }
        content.addView(c, lp(top = 12f))
    }

    private var toastForgotten = false

    private fun tips() {
        val c = card()
        c.addView(text(getString(R.string.tips_title), 16f, R.color.ink, bold = true))
        for (tip in listOf(R.string.tip_glide, R.string.tip_space, R.string.tip_delete, R.string.tip_mic, R.string.tip_lang)) {
            c.addView(text("·  " + getString(tip), 13.5f, R.color.soft), lp(top = 8f))
        }
        content.addView(c, lp(top = 12f))
    }

    // --- sponsor -------------------------------------------------------------------

    private fun sponsor() {
        val v = sponsorView ?: run {
            val ad = Sponsor.dueToday(this, prefs) ?: return
            prefs.sponsorDay = Sponsor.today()
            sponsorCard(ad).also { sponsorView = it }
        }
        (v.parent as? ViewGroup)?.removeView(v)
        content.addView(v, lp(top = 18f))
    }

    /**
     * Inline, like any other card: a hairline fills over the ad's length,
     * Skip appears after five seconds, and the card folds away at the end.
     */
    private fun sponsorCard(ad: Sponsor): View {
        val c = card()
        var folded = false
        fun fold() {
            if (folded) return
            folded = true
            val from = c.height
            ValueAnimator.ofFloat(1f, 0f).apply {
                duration = 360
                addUpdateListener {
                    val f = it.animatedValue as Float
                    c.alpha = f
                    c.layoutParams = c.layoutParams.apply { height = (from * f).toInt() }
                }
                doOnEnd {
                    (c.parent as? ViewGroup)?.removeView(c)
                    sponsorView = null
                }
                start()
            }
        }

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(
            text(getString(R.string.sponsor_label).uppercase() + "  ·  " + ad.brand, 11f, R.color.faint).apply {
                letterSpacing = 0.08f
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )
        val skip = text("", 12f, R.color.faint)
        head.addView(skip)
        var left = 5
        val tick = object : Runnable {
            override fun run() {
                if (left > 0) {
                    skip.text = getString(R.string.sponsor_skip_in, left)
                    left--
                    main.postDelayed(this, 1000)
                } else {
                    skip.text = getString(R.string.sponsor_skip)
                    skip.setTextColor(color(R.color.soft))
                    skip.setOnClickListener { fold() }
                }
            }
        }
        tick.run()
        c.addView(head)

        c.addView(text(ad.headline, 16f, R.color.ink, bold = true), lp(top = 10f))
        if (ad.body.isNotBlank()) c.addView(text(ad.body, 13.5f, R.color.soft), lp(top = 6f))
        c.addView(pill(ad.cta, primary = false, enabled = true) { open(ad.link) }, lp(top = 14f, wrap = true))

        val track = FrameLayout(this).apply { setBackgroundColor(color(R.color.line)) }
        val fill = View(this).apply {
            setBackgroundColor(color(R.color.steel))
            pivotX = 0f
            scaleX = 0f
        }
        track.addView(fill, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        c.addView(track, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(2f)).apply { topMargin = px(16f) })
        fill.animate().scaleX(1f).setDuration(ad.seconds * 1000L).setInterpolator(LinearInterpolator())
            .withEndAction { fold() }.start()
        return c
    }

    private fun open(link: String) {
        val intent = if (link.startsWith("mailto:")) Intent(Intent.ACTION_SENDTO, Uri.parse(link))
        else Intent(Intent.ACTION_VIEW, Uri.parse(link))
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        }
    }

    private object NoEvents : Voice.Events {
        override fun onListening() {}
        override fun onPartial(text: String) {}
        override fun onFinal(text: String) {}
        override fun onProblem(message: String) {}
        override fun onIdle() {}
    }

    // --- bits ----------------------------------------------------------------------

    /** A rounded button: light for the step to do now, outlined otherwise. */
    private fun pill(label: String, primary: Boolean, enabled: Boolean, onClick: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        setPadding(px(18f), px(10f), px(18f), px(10f))
        setTextColor(color(if (primary) R.color.void_ else if (enabled) R.color.ink else R.color.faint))
        background = rounded(
            if (primary) R.color.ink else R.color.raised,
            20f,
            if (primary) R.color.ink else R.color.line_strong,
        )
        isEnabled = enabled
        alpha = if (enabled) 1f else 0.5f
        setOnClickListener { onClick() }
    }

    private fun text(s: String, size: Float, colorId: Int, bold: Boolean = false) = TextView(this).apply {
        text = s
        textSize = size
        setTextColor(color(colorId))
        if (bold) typeface = Typeface.DEFAULT_BOLD
        setLineSpacing(0f, 1.2f)
    }

    private fun lp(top: Float, wrap: Boolean = false) = LinearLayout.LayoutParams(
        if (wrap) ViewGroup.LayoutParams.WRAP_CONTENT else ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
    ).apply { topMargin = px(top) }

    private fun rounded(fill: Int, radius: Float, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color(fill))
        cornerRadius = radius * dp
        if (stroke != null) setStroke(px(1f), color(stroke))
    }

    /** Lays children out left to right, wrapping to the next line: the language chips. */
    private class Flow(context: Context, private val gap: Int) : ViewGroup(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val maxW = MeasureSpec.getSize(widthMeasureSpec)
            var x = 0
            var y = 0
            var rowH = 0
            for (i in 0 until childCount) {
                val c = getChildAt(i)
                measureChild(c, MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST), MeasureSpec.UNSPECIFIED)
                if (x > 0 && x + c.measuredWidth > maxW) {
                    x = 0
                    y += rowH + gap
                    rowH = 0
                }
                x += c.measuredWidth + gap
                rowH = maxOf(rowH, c.measuredHeight)
            }
            setMeasuredDimension(maxW, y + rowH)
        }

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            val maxW = r - l
            var x = 0
            var y = 0
            var rowH = 0
            for (i in 0 until childCount) {
                val c = getChildAt(i)
                if (x > 0 && x + c.measuredWidth > maxW) {
                    x = 0
                    y += rowH + gap
                    rowH = 0
                }
                c.layout(x, y, x + c.measuredWidth, y + c.measuredHeight)
                x += c.measuredWidth + gap
                rowH = maxOf(rowH, c.measuredHeight)
            }
        }
    }
}
