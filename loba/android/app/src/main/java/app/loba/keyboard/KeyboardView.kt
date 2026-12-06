package app.loba.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The keyboard, drawn in code so there is one file to read.
 *
 * Top strip: the language (tap to switch), what the mic is hearing, and the
 * mic key. Below: letters or symbols. The mic key is the largest target on
 * the strip on purpose: it is the reason this keyboard exists.
 */
@SuppressLint("ViewConstructor")
class KeyboardView(context: Context, private val keys: Keys) : LinearLayout(context) {

    interface Keys {
        fun text(s: String)
        fun delete()
        fun enter()
        fun space()
        fun mic()
        fun language()
        fun nextKeyboard()
    }

    private enum class Shift { OFF, ONCE, LOCKED }

    private val dp = resources.displayMetrics.density
    private fun px(v: Float) = (v * dp).toInt()
    private fun color(id: Int) = context.getColor(id)

    private var symbols = false
    private var shift = Shift.ONCE
    private var lastShiftTap = 0L
    private var enterLabel = "↵"

    private val langChip = TextView(context)
    private val status = TextView(context)
    private val micKey = TextView(context)
    private val rows = LinearLayout(context)

    init {
        orientation = VERTICAL
        setBackgroundColor(color(R.color.base))
        setPadding(px(4f), px(6f), px(4f), px(8f))

        val strip = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(px(4f), 0, px(4f), px(6f))
        }
        langChip.apply {
            setTextColor(color(R.color.ink))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            background = rounded(R.color.raised, 14f, R.color.line_strong)
            setPadding(px(12f), px(6f), px(12f), px(6f))
            setOnClickListener {
                tap(it)
                keys.language()
            }
        }
        status.apply {
            setTextColor(color(R.color.soft))
            textSize = 14f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.START
            setPadding(px(12f), 0, px(12f), 0)
        }
        micKey.apply {
            text = "🎙"
            textSize = 20f
            gravity = Gravity.CENTER
            contentDescription = context.getString(R.string.mic)
            setOnClickListener {
                tap(it)
                keys.mic()
            }
        }
        strip.addView(langChip, LayoutParams(LayoutParams.WRAP_CONTENT, px(32f)))
        strip.addView(status, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        strip.addView(micKey, LayoutParams(px(76f), px(40f)))
        addView(strip)

        rows.orientation = VERTICAL
        addView(rows)
        setListening(false)
        build()
    }

    // --- state from the service -------------------------------------------------

    fun setLanguage(lang: Lang) {
        langChip.text = lang.short
        langChip.contentDescription = lang.name
        build()
    }

    fun setEnterLabel(label: String) {
        enterLabel = label
        build()
    }

    /** Capitalise the next letter (start of a field or a sentence). */
    fun autoShift(on: Boolean) {
        if (shift == Shift.LOCKED) return
        val next = if (on) Shift.ONCE else Shift.OFF
        if (next != shift) {
            shift = next
            build()
        }
    }

    fun setListening(on: Boolean) {
        micKey.background = rounded(
            if (on) R.color.steel else R.color.raised,
            20f,
            if (on) R.color.steel else R.color.line_strong,
        )
        micKey.setTextColor(color(if (on) R.color.void_ else R.color.ink))
        status.setTextColor(color(if (on) R.color.ink else R.color.soft))
        if (!on && status.text == context.getString(R.string.listening)) status.text = ""
    }

    fun setStatus(text: String) {
        status.text = text
    }

    // --- layout -------------------------------------------------------------------

    private fun build() {
        rows.removeAllViews()
        val upper = shift != Shift.OFF
        val letters = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        if (!symbols) {
            rows.addView(row(letters[0].map { charKey(it, upper) }))
            rows.addView(row(letters[1].map { charKey(it, upper) }, inset = 0.5f))
            rows.addView(row(listOf(shiftKey()) + letters[2].map { charKey(it, upper) } + deleteKey()))
        } else {
            rows.addView(row("1234567890".map { charKey(it, false) }))
            rows.addView(row("@#$%&-+()/".map { charKey(it, false) }))
            rows.addView(row("*\"':;!?".map { charKey(it, false) } + deleteKey()))
        }
        rows.addView(
            row(
                listOf(
                    key(
                        if (symbols) context.getString(R.string.letters) else context.getString(R.string.symbols),
                        weight = 1.4f, dark = true, textSize = 14f,
                    ) {
                        symbols = !symbols
                        build()
                    },
                    key("🌐", weight = 1f, dark = true, description = context.getString(R.string.switch_keyboard)) {
                        keys.nextKeyboard()
                    },
                    charKey(',', false),
                    key(langChip.contentDescription?.toString() ?: context.getString(R.string.space), weight = 4.2f, textSize = 13f, soft = true) {
                        keys.space()
                    },
                    charKey('.', false),
                    key(enterLabel, weight = 1.6f, dark = true, textSize = 16f) { keys.enter() },
                ),
            ),
        )
    }

    private fun row(items: List<View>, inset: Float = 0f): LinearLayout =
        LinearLayout(context).apply {
            orientation = HORIZONTAL
            weightSum = items.sumOf { ((it.layoutParams as? LayoutParams)?.weight ?: 1f).toDouble() }.toFloat() + inset * 2
            gravity = Gravity.CENTER_HORIZONTAL
            items.forEach { addView(it) }
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, px(52f))
        }

    private fun charKey(c: Char, upper: Boolean): View {
        val label = if (upper) c.uppercaseChar().toString() else c.toString()
        return key(label) {
            keys.text(label)
            if (shift == Shift.ONCE) {
                shift = Shift.OFF
                build()
            }
        }
    }

    private fun shiftKey(): View {
        val label = when (shift) {
            Shift.OFF -> "⇧"
            Shift.ONCE -> "⬆"
            Shift.LOCKED -> "⇪"
        }
        return key(label, weight = 1.4f, dark = shift == Shift.OFF) {
            val now = System.currentTimeMillis()
            shift = when {
                shift == Shift.LOCKED -> Shift.OFF
                now - lastShiftTap < 350 -> Shift.LOCKED // double tap locks
                shift == Shift.ONCE -> Shift.OFF
                else -> Shift.ONCE
            }
            lastShiftTap = now
            build()
        }
    }

    private val repeat = Handler(Looper.getMainLooper())

    /** Delete repeats while held, slowly at first, like every phone keyboard. */
    @SuppressLint("ClickableViewAccessibility")
    private fun deleteKey(): View {
        val v = key("⌫", weight = 1.4f, dark = true, description = "Delete") {}
        v.setOnClickListener(null)
        var step: Runnable? = null
        v.setOnTouchListener { view, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    view.isPressed = true
                    tap(view)
                    keys.delete()
                    var delay = 380L
                    step = object : Runnable {
                        override fun run() {
                            keys.delete()
                            delay = (delay * 0.8).toLong().coerceAtLeast(45L)
                            repeat.postDelayed(this, delay)
                        }
                    }
                    repeat.postDelayed(step!!, delay)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    view.isPressed = false
                    step?.let { repeat.removeCallbacks(it) }
                }
            }
            true
        }
        return v
    }

    private fun key(
        label: String,
        weight: Float = 1f,
        dark: Boolean = false,
        soft: Boolean = false,
        textSize: Float = 21f,
        description: String? = null,
        onTap: () -> Unit,
    ): View {
        val face = TextView(context).apply {
            text = label
            this.textSize = textSize
            gravity = Gravity.CENTER
            setTextColor(color(if (soft) R.color.soft else R.color.ink))
            background = keyBackground(dark)
            contentDescription = description ?: label
        }
        return FrameLayout(context).apply {
            setPadding(px(3f), px(4f), px(3f), px(4f))
            addView(face, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, weight)
            setOnClickListener {
                tap(it)
                onTap()
            }
            // Let the pressed state reach the key face.
            isClickable = true
            face.isDuplicateParentStateEnabled = true
        }
    }

    private fun keyBackground(dark: Boolean): android.graphics.drawable.StateListDrawable {
        val normal = rounded(if (dark) R.color.card else R.color.raised, 7f)
        val pressed = rounded(R.color.line_strong, 7f)
        return android.graphics.drawable.StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun rounded(fill: Int, radius: Float, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color(fill))
        cornerRadius = radius * dp
        if (stroke != null) setStroke(px(1f), color(stroke))
    }

    private fun tap(v: View) {
        v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
}
