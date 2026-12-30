package app.loba.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.animation.ValueAnimator
import android.graphics.Typeface
import android.view.animation.AccelerateDecelerateInterpolator
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.hypot

/**
 * The keyboard, drawn in code so there is one file to read.
 *
 * Top strip: the language (tap to switch), what the mic is hearing or the
 * glide suggestions, and the mic key. Below: letters or symbols.
 *
 * Touch is handled by the whole key area, not key by key, which is what
 * lets a finger glide across letters, slide along the space bar to move the
 * cursor, swipe left from delete to remove words, and change its mind by
 * sliding to the next key before lifting. The buzz happens on touch down,
 * the moment the finger lands, not when it lifts.
 */
@SuppressLint("ViewConstructor")
class KeyboardView(context: Context, private val keys: Keys) : LinearLayout(context) {

    interface Keys {
        fun text(s: String)
        fun delete()
        fun deleteWord()
        fun moveCursor(by: Int)
        fun enter()
        fun space()
        fun mic()
        fun language()
        fun nextKeyboard()
        /** A glide's path in key widths, for the service to decode and type. */
        fun glide(path: List<Glide.Pt>, capitalise: Boolean)
        fun pickSuggestion(word: String)
        /** A clipboard action from the editor: android.R.id.copy, cut, paste or selectAll. */
        fun clipboard(action: Int)
    }

    private enum class Shift { OFF, ONCE, LOCKED }
    private enum class Kind { CHAR, SHIFT, DELETE, SPACE, OTHER }

    private class Key(val view: View, val kind: Kind, val char: Char?, val onTap: () -> Unit)

    private val dp = resources.displayMetrics.density
    private fun px(v: Float) = (v * dp).toInt()
    private fun color(id: Int) = context.getColor(id)

    private var symbols = false
    private var shift = Shift.ONCE
    private var lastShiftTap = 0L
    private var enterIcon = R.drawable.ic_enter
    private var spaceLabel = ""
    /** Whether the current language glides (Chinese, Japanese, Korean don't). */
    var glideEnabled = true

    private val langChip = TextView(context)
    private val status = TextView(context)
    private val suggestions = LinearLayout(context)
    private val micKey = ImageView(context)
    private val bigMic = ImageView(context)
    private val voiceHint = TextView(context)
    private val voiceLang = TextView(context)
    private val clipKey = ImageView(context)
    private val emojiKey = ImageView(context)
    private val emojiPage = LinearLayout(context)
    private val emojiSearch = TextView(context)
    private val emojiList = LinearLayout(context)
    private val emojiBar = HorizontalScrollView(context)
    private val emojiRow = LinearLayout(context)
    private val pages = FrameLayout(context)
    private val voicePage = LinearLayout(context)
    private val clipPage = LinearLayout(context)
    private val clipHint = TextView(context)
    private val clipScroll = HorizontalScrollView(context)
    private val clipRow = LinearLayout(context)

    private enum class Page { KEYS, VOICE, CLIP, EMOJI }
    private var page = Page.KEYS
    private var emojiOn = true
    private var numberOn = false
    /** Height of the digit row above the letters, so glide maps rows correctly. */
    private var letterOffset = 0
    /** What the emoji search has been typed so far. */
    private var emojiQuery = ""
    /** The category open in the emoji dropdown, or -1 for none. */
    private var emojiOpen = -1
    private val area = KeyArea(context)
    private val rows = LinearLayout(context)
    private val registry = ArrayList<Key>()

    private val haptics = Haptics(context)

    /** Key vibration, 0 (off) to 5. */
    fun setHaptics(level: Int) {
        haptics.level = level
    }

    /** The navigation bar's height at the bottom of the screen (gesture bar or buttons). */
    private var navBottom = 0

    /** A slow breath while the mic is open; the level from the voice adds to it. */
    // Declared before init: init calls setListening(), which uses these.
    private var breath = 1f
    private var level = 0f
    private val breathing: ValueAnimator = ValueAnimator.ofFloat(1f, 1.08f).apply {
        duration = 900
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        interpolator = AccelerateDecelerateInterpolator()
        addUpdateListener {
            breath = it.animatedValue as Float
            applyScale()
        }
    }

    init {
        orientation = VERTICAL
        setBackgroundColor(color(R.color.base))
        setPadding(px(4f), px(6f), px(4f), px(8f))
        // The keyboard is drawn edge to edge, so on phones with a navigation bar
        // (Samsung's especially) the bottom row sits under it. Keep the keys above it.
        setOnApplyWindowInsetsListener { _, insets ->
            val bottom = insets.getInsets(WindowInsets.Type.systemBars()).bottom
            if (bottom != navBottom) {
                navBottom = bottom
                setPadding(px(4f), px(6f), px(4f), px(8f) + bottom)
            }
            insets
        }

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
                buzz()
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
        // Three fixed slots, no scrolling: a scroller waits to see whether a
        // touch is a scroll before it lets the tap through, which made taps miss.
        suggestions.orientation = HORIZONTAL
        suggestions.visibility = GONE
        micKey.apply {
            setImageResource(R.drawable.ic_mic)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = context.getString(R.string.mic)
            background = rounded(R.color.raised, 14f, R.color.line_strong)
            setOnClickListener {
                buzz()
                showPage(if (page == Page.VOICE) Page.KEYS else Page.VOICE)
            }
        }
        styleIcon(clipKey, R.drawable.ic_clipboard, context.getString(R.string.clip)) {
            showPage(if (page == Page.CLIP) Page.KEYS else Page.CLIP)
        }
        styleIcon(emojiKey, R.drawable.ic_emoji, context.getString(R.string.emoji_open)) {
            showPage(if (page == Page.EMOJI) Page.KEYS else Page.EMOJI)
        }
        bigMic.apply {
            setImageResource(R.drawable.ic_mic)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = context.getString(R.string.mic)
            setOnClickListener {
                buzz()
                keys.mic()
            }
        }
        strip.addView(langChip, LayoutParams(LayoutParams.WRAP_CONTENT, px(32f)))
        strip.addView(status, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f))
        strip.addView(suggestions, LayoutParams(0, px(44f), 1f))
        strip.addView(emojiKey, LayoutParams(px(44f), px(40f)).apply { marginEnd = px(4f) })
        strip.addView(clipKey, LayoutParams(px(44f), px(40f)).apply { marginEnd = px(4f) })
        strip.addView(micKey, LayoutParams(px(56f), px(40f)))
        addView(strip)

        emojiBar.isHorizontalScrollBarEnabled = false
        emojiRow.orientation = HORIZONTAL
        emojiRow.gravity = Gravity.CENTER_VERTICAL
        emojiRow.setPadding(px(4f), 0, px(4f), 0)
        emojiBar.addView(emojiRow)
        addView(emojiBar, LayoutParams(LayoutParams.MATCH_PARENT, px(44f)))
        buildEmojiRow()

        rows.orientation = VERTICAL
        // The key area is exactly as tall as its rows. (A full-size overlay
        // child here once let it grow to half the screen.)
        area.addView(rows, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        pages.addView(area, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        buildVoicePage()
        buildClipPage()
        buildEmojiPage()
        pages.addView(emojiPage, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        pages.addView(voicePage, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        pages.addView(clipPage, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        addView(pages, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        showPage(Page.KEYS)
        setListening(false)
        build()
    }

    // --- state from the service -------------------------------------------------

    fun setLanguage(lang: Lang) {
        langChip.text = lang.short
        langChip.contentDescription = lang.name
        voiceLang.text = lang.short
        voiceLang.contentDescription = lang.name
        spaceLabel = lang.name
        build()
    }

    fun setEnterIcon(icon: Int) {
        enterIcon = icon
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

    private fun applyScale() {
        // Speech pushes the button out a little more than the breath alone.
        val s = breath + 0.12f * level
        bigMic.scaleX = s
        bigMic.scaleY = s
    }

    /** The mic is open: the screen stays on, the button breathes and responds to the voice. */
    fun setListening(on: Boolean) {
        bigMic.background = rounded(
            if (on) R.color.steel else R.color.raised,
            42f,
            if (on) R.color.steel else R.color.line_strong,
        )
        bigMic.imageTintList = ColorStateList.valueOf(color(if (on) R.color.void_ else R.color.ink))
        micKey.imageTintList = ColorStateList.valueOf(color(if (on) R.color.steel else R.color.ink))
        voiceHint.text = context.getString(if (on) R.string.voice_finish else R.string.voice_tap)
        status.setTextColor(color(if (on) R.color.ink else R.color.soft))
        if (!on && status.text == context.getString(R.string.listening)) status.text = ""
        keepScreenOn = on
        if (on) {
            if (!breathing.isStarted) breathing.start()
        } else {
            breathing.cancel()
            breath = 1f
            level = 0f
            applyScale()
        }
    }

    /** Loudness of the voice, 0 to 1, from the recogniser. Smoothed so it moves, not jitters. */
    fun setLevel(to: Float) {
        level += (to - level) * 0.35f
        applyScale()
    }

    fun setStatus(text: String) {
        showSuggestions(emptyList())
        status.text = text
        // While listening, the panel shows what is being heard; otherwise the prompt.
        if (text.isNotEmpty()) voiceHint.text = text
        else voiceHint.text = context.getString(if (keepScreenOn) R.string.voice_finish else R.string.voice_tap)
    }

    /**
     * Words on the strip: glide alternatives, completions while typing, or
     * a correction. [bold] marks the one that space would type (-1: none).
     */
    /**
     * Three slots, left to right. An empty string leaves its slot blank, so a
     * word never moves to another place on the strip. [bold] is the slot space
     * would type (-1: none).
     */
    fun showSuggestions(words: List<String>, bold: Int = 0) {
        suggestions.removeAllViews()
        if (words.all { it.isEmpty() }) {
            suggestions.visibility = GONE
            status.visibility = VISIBLE
            return
        }
        status.visibility = GONE
        suggestions.visibility = VISIBLE
        for (i in 0 until 3) {
            val w = words.getOrNull(i).orEmpty()
            val centre = i == bold
            suggestions.addView(TextView(context).apply {
                text = w
                textSize = 15f
                setTextColor(color(if (centre) R.color.ink else R.color.soft))
                if (centre) typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setPadding(px(6f), 0, px(6f), 0)
                background = if (centre && w.isNotEmpty()) rounded(R.color.raised, 16f) else null
                if (w.isNotEmpty()) {
                    setOnClickListener {
                        buzz()
                        keys.pickSuggestion(w)
                    }
                }
            }, LayoutParams(0, LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = px(3f)
                marginEnd = px(3f)
            })
        }
    }

    // --- layout -------------------------------------------------------------------

    private fun build() {
        rows.removeAllViews()
        registry.clear()
        val upper = shift != Shift.OFF
        letterOffset = if (numberOn && !symbols) px(52f) else 0
        if (!symbols) {
            if (numberOn) rows.addView(row("1234567890".map { charKey(it, false) }))
            rows.addView(row("qwertyuiop".map { charKey(it, upper) }))
            rows.addView(row("asdfghjkl".map { charKey(it, upper) }, inset = 0.5f))
            rows.addView(row(listOf(shiftKey()) + "zxcvbnm".map { charKey(it, upper) } + deleteKey()))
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
                    key("", weight = 1f, dark = true, icon = R.drawable.ic_globe, description = context.getString(R.string.switch_keyboard)) {
                        keys.nextKeyboard()
                    },
                    charKey(',', false),
                    key(spaceLabel.ifEmpty { context.getString(R.string.space) }, weight = 4.2f, textSize = 13f, soft = true, kind = Kind.SPACE) {
                        keys.space()
                    },
                    charKey('.', false),
                    key("", weight = 1.6f, dark = true, icon = enterIcon, description = "Enter") { keys.enter() },
                ),
            ),
        )
    }

    private fun row(items: List<View>, inset: Float = 0f, height: Float = 52f): LinearLayout =
        LinearLayout(context).apply {
            orientation = HORIZONTAL
            weightSum = items.sumOf { ((it.layoutParams as? LayoutParams)?.weight ?: 1f).toDouble() }.toFloat() + inset * 2
            gravity = Gravity.CENTER_HORIZONTAL
            items.forEach { addView(it) }
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, px(height))
        }

    private fun charKey(c: Char, upper: Boolean): View {
        val label = if (upper) c.uppercaseChar().toString() else c.toString()
        return key(label, kind = Kind.CHAR, char = c) {
            keys.text(label)
            if (shift == Shift.ONCE) {
                shift = Shift.OFF
                build()
            }
        }
    }

    private fun shiftKey(): View {
        val icon = when (shift) {
            Shift.OFF -> R.drawable.ic_shift
            Shift.ONCE -> R.drawable.ic_shift_on
            Shift.LOCKED -> R.drawable.ic_caps
        }
        return key("", weight = 1.4f, dark = shift == Shift.OFF, icon = icon, description = "Shift", kind = Kind.SHIFT) {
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

    private fun deleteKey(panel: Boolean = false): View =
        key("", weight = 1.4f, dark = true, icon = R.drawable.ic_delete, description = "Delete", kind = Kind.DELETE, panel = panel) { keys.delete() }

    private fun key(
        label: String,
        weight: Float = 1f,
        dark: Boolean = false,
        soft: Boolean = false,
        textSize: Float = 21f,
        description: String? = null,
        kind: Kind = Kind.OTHER,
        char: Char? = null,
        icon: Int? = null,
        panel: Boolean = false,
        onTap: () -> Unit,
    ): View {
        val face: View = if (icon != null) {
            // Flat line icons, never emoji: emoji glyphs come out in colour
            // and 3D on many phones.
            ImageView(context).apply {
                setImageResource(icon)
                scaleType = ImageView.ScaleType.CENTER
                imageTintList = ColorStateList.valueOf(color(R.color.ink))
                background = keyBackground(dark)
                contentDescription = description ?: label
                isDuplicateParentStateEnabled = true
            }
        } else {
            TextView(context).apply {
                text = label
                this.textSize = textSize
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(color(if (soft) R.color.soft else R.color.ink))
                background = keyBackground(dark)
                contentDescription = description ?: label
                isDuplicateParentStateEnabled = true
            }
        }
        val holder = FrameLayout(context).apply {
            setPadding(px(3f), px(4f), px(3f), px(4f))
            addView(face, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            layoutParams = LayoutParams(0, LayoutParams.MATCH_PARENT, weight)
        }
        if (panel) {
            // Panels sit outside the key area, so they take their own taps.
            holder.setOnClickListener {
                buzz()
                onTap()
            }
        } else {
            registry.add(Key(holder, kind, char, onTap))
        }
        return holder
    }

    // --- touch ----------------------------------------------------------------------

    private val repeat = Handler(Looper.getMainLooper())

    /**
     * Owns every touch on the keys: taps, a glide, a space-bar slide or a
     * delete swipe. Each finger is followed by its own id, so two thumbs
     * typing fast stay two separate taps. Touch-down buzzes at once and
     * starts delete's repeat.
     */
    private inner class KeyArea(context: Context) : FrameLayout(context) {
        private var down: Key? = null
        private var pressed: Key? = null
        private var downX = 0f
        private var downY = 0f
        private var lastX = 0f
        private var gliding = false
        private var slid = false
        private var wordsDeleted = 0
        private val path = ArrayList<Glide.Pt>()
        private var repeatStep: Runnable? = null
        private val loc = IntArray(2)
        private val me = IntArray(2)
        private val rect = Rect()

        // The glide trail, drawn over the keys by this view itself rather
        // than by a separate full-size overlay.
        private val trailPath = Path()
        private var trailOn = false
        private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f * dp
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            color = context.getColor(R.color.steel)
            alpha = 170
        }

        init {
            setWillNotDraw(false)
        }

        override fun dispatchDraw(canvas: Canvas) {
            super.dispatchDraw(canvas)
            if (trailOn) canvas.drawPath(trailPath, trailPaint)
        }

        private fun trailStart(x: Float, y: Float) {
            trailPath.reset()
            trailPath.moveTo(x, y)
            trailOn = true
            invalidate()
        }

        private fun trailAdd(x: Float, y: Float) {
            trailPath.lineTo(x, y)
            invalidate()
        }

        private fun trailClear() {
            trailOn = false
            trailPath.reset()
            invalidate()
        }

        override fun onInterceptTouchEvent(ev: MotionEvent) = true

        private fun keyWidth(): Float = rows.width / 10f

        /** Two letter keys at least two keys apart on the layout. */
        private fun farFrom(a: Key, b: Key): Boolean {
            val pa = a.char?.let { Glide.QWERTY[it.lowercaseChar()] } ?: return true
            val pb = b.char?.let { Glide.QWERTY[it.lowercaseChar()] } ?: return true
            return hypot(pa.first - pb.first, pa.second - pb.second) >= 1.9f
        }

        private fun keyAt(x: Float, y: Float): Key? {
            getLocationOnScreen(me)
            for (k in registry) {
                k.view.getLocationOnScreen(loc)
                rect.set(loc[0] - me[0], loc[1] - me[1], loc[0] - me[0] + k.view.width, loc[1] - me[1] + k.view.height)
                if (rect.contains(x.toInt(), y.toInt())) return k
            }
            return null
        }

        private fun press(k: Key?) {
            if (pressed === k) return
            pressed?.view?.isPressed = false
            pressed = k
            k?.view?.isPressed = true
        }

        /** A touch point in the decoder's units: key widths, rows ROW apart. */
        private fun unit(x: Float, y: Float): Glide.Pt {
            val rowH = (rows.getChildAt(0)?.height ?: px(52f)).toFloat()
            return Glide.Pt((x - rows.left) / keyWidth(), (y - rows.top - letterOffset) / rowH * Glide.ROW)
        }

        /** The finger this gesture follows; a newer finger takes over. */
        private var activeId = -1
        private var downAt = 0L

        private fun begin(x: Float, y: Float, id: Int, time: Long) {
            activeId = id
            val k = keyAt(x, y)
            down = k
            if (k == null) return
            buzz()
            press(k)
            downX = x
            downY = y
            lastX = x
            downAt = time
            gliding = false
            slid = false
            wordsDeleted = 0
            path.clear()
            path.add(unit(x, y))
            if (k.kind == Kind.DELETE) startRepeat()
        }

        /**
         * The gesture ends. A tap types the key the finger LANDED on, the
         * way fast typists expect: a thumb drifting while it lifts, or the
         * next thumb landing early, must not change the letter.
         */
        private fun finish(x: Float, y: Float) {
            val k = down
            stopRepeat()
            when {
                k == null -> {}
                gliding -> {
                    path.add(unit(x, y))
                    trailClear()
                    keys.glide(path.toList(), shift != Shift.OFF)
                    if (shift == Shift.ONCE) {
                        shift = Shift.OFF
                        build()
                    }
                }
                k.kind == Kind.SPACE -> if (!slid) k.onTap()
                k.kind == Kind.DELETE -> {}
                else -> k.onTap()
            }
            press(null)
            down = null
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> begin(e.x, e.y, e.getPointerId(0), e.eventTime)

                MotionEvent.ACTION_POINTER_DOWN -> {
                    // A second thumb landed before the first lifted: fast
                    // two-thumb typing. The first finger's key counts now,
                    // and the new finger starts its own tap. Mid-glide, a
                    // stray second touch is ignored.
                    if (gliding) return true
                    if (down != null) finish(downX, downY)
                    val i = e.actionIndex
                    begin(e.getX(i), e.getY(i), e.getPointerId(i), e.eventTime)
                }

                MotionEvent.ACTION_MOVE -> {
                    val i = e.findPointerIndex(activeId)
                    val k = down
                    if (i < 0 || k == null) return true
                    val x = e.getX(i)
                    val y = e.getY(i)
                    val kw = keyWidth()
                    when (k.kind) {
                        Kind.CHAR -> {
                            path.add(unit(x, y))
                            // Only a deliberate slide starts a glide: one
                            // finger held a moment, well over a key away, and
                            // onto a key that is not the next-door one. A
                            // thumb rolling onto a neighbour is a tap, not a
                            // glide, and must never draw a trail.
                            if (!gliding && glideEnabled && !symbols && e.pointerCount == 1 &&
                                e.eventTime - downAt > 120 &&
                                hypot(x - downX, y - downY) > 1.8f * kw &&
                                keyAt(x, y)?.let { it !== k && farFrom(k, it) } == true
                            ) {
                                gliding = true
                                press(null)
                                trailStart(downX, downY)
                            }
                            if (gliding) trailAdd(x, y)
                        }
                        Kind.SPACE -> {
                            // Slide along the space bar to move the cursor.
                            val step = 0.45f * kw
                            val moves = ((x - lastX) / step).toInt()
                            if (moves != 0 && (slid || abs(x - downX) > 0.4f * kw)) {
                                slid = true
                                keys.moveCursor(moves)
                                lastX += moves * step
                                buzz()
                            }
                        }
                        Kind.DELETE -> {
                            // Swipe left from delete: one word per step.
                            val words = ((downX - x) / (0.8f * kw)).toInt()
                            if (words > 0) stopRepeat()
                            while (wordsDeleted < words) {
                                keys.deleteWord()
                                wordsDeleted++
                                buzz()
                            }
                        }
                        else -> {}
                    }
                }

                MotionEvent.ACTION_POINTER_UP -> {
                    val i = e.actionIndex
                    if (e.getPointerId(i) == activeId) {
                        finish(e.getX(i), e.getY(i))
                        activeId = -1
                    }
                }

                MotionEvent.ACTION_UP -> {
                    if (e.getPointerId(0) == activeId) finish(e.x, e.y)
                    activeId = -1
                }

                MotionEvent.ACTION_CANCEL -> {
                    stopRepeat()
                    trailClear()
                    press(null)
                    down = null
                    activeId = -1
                }
            }
            return true
        }

        /** Held delete repeats, slowly at first, like every phone keyboard. */
        private fun startRepeat() {
            keys.delete()
            var delay = 380L
            repeatStep = object : Runnable {
                override fun run() {
                    keys.delete()
                    delay = (delay * 0.8).toLong().coerceAtLeast(45L)
                    repeat.postDelayed(this, delay)
                }
            }.also { repeat.postDelayed(it, delay) }
        }

        private fun stopRepeat() {
            repeatStep?.let { repeat.removeCallbacks(it) }
            repeatStep = null
        }
    }

    // --- bits ----------------------------------------------------------------------

    private fun keyBackground(dark: Boolean): StateListDrawable {
        val normal = rounded(if (dark) R.color.card else R.color.raised, 7f)
        val pressed = rounded(R.color.line_strong, 7f)
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), pressed)
            addState(intArrayOf(), normal)
        }
    }

    private fun rounded(fill: Int, radius: Float, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color(fill))
        cornerRadius = radius * dp
        if (stroke != null) setStroke(px(1f), color(stroke))
    }

    // --- pages, emoji, clipboard and look ----------------------------------------

    /** Show one page. The page that appears fades in, so switching feels like one surface. */
    private fun showPage(p: Page) {
        val changed = p != page
        page = p
        area.visibility = if (p == Page.KEYS) VISIBLE else GONE
        voicePage.visibility = if (p == Page.VOICE) VISIBLE else GONE
        clipPage.visibility = if (p == Page.CLIP) VISIBLE else GONE
        emojiPage.visibility = if (p == Page.EMOJI) VISIBLE else GONE
        emojiBar.visibility = if (p == Page.KEYS && emojiOn) VISIBLE else GONE
        if (!changed) return
        if (p == Page.EMOJI) {
            emojiQuery = ""
            renderEmoji()
        }
        val shown: View = when (p) {
            Page.KEYS -> area
            Page.VOICE -> voicePage
            Page.CLIP -> clipPage
            Page.EMOJI -> emojiPage
        }
        shown.alpha = 0f
        shown.animate().alpha(1f).setDuration(140L).start()
    }

    /** Settings from the setup screen, applied each time the keyboard opens. */
    fun applySettings(emoji: Boolean, numbers: Boolean, glass: Boolean) {
        emojiOn = emoji
        numberOn = numbers
        if (glass) background = glassBoard() else setBackgroundColor(color(R.color.base))
        build()
        showPage(Page.KEYS)
    }

    /** Glass: a see-through board with a hairline edge. Keys stay solid so they read. */
    private fun glassBoard() = GradientDrawable().apply {
        setColor((0xC8 shl 24) or (color(R.color.base) and 0x00FFFFFF))
        setStroke(px(1f), 0x33FFFFFF)
    }

    /** A flat line icon that behaves like a key. */
    private fun styleIcon(v: ImageView, icon: Int, desc: String, onTap: () -> Unit): ImageView = v.apply {
        setImageResource(icon)
        scaleType = ImageView.ScaleType.CENTER
        imageTintList = ColorStateList.valueOf(color(R.color.ink))
        background = rounded(R.color.raised, 14f, R.color.line_strong)
        setPadding(px(10f), px(6f), px(10f), px(6f))
        contentDescription = desc
        setOnClickListener {
            buzz()
            onTap()
        }
    }

    /** The quick row above the keys: the first button opens the emoji dropdown. */
    private fun buildEmojiRow() {
        emojiRow.removeAllViews()
        emojiRow.addView(
            styleIcon(ImageView(context), R.drawable.ic_emoji, context.getString(R.string.emoji_open)) { showPage(Page.EMOJI) },
            LayoutParams(px(42f), px(36f)).apply { marginEnd = px(6f) },
        )
        // A short row only: the dropdown holds the rest, so the bar stays light.
        for (e in Emoji.groups[0].emojis.take(60)) {
            emojiRow.addView(
                TextView(context).apply {
                    text = e.s
                    textSize = 24f
                    gravity = Gravity.CENTER
                    contentDescription = e.name
                    setOnClickListener {
                        buzz()
                        keys.text(e.s)
                    }
                },
                LayoutParams(px(42f), px(40f)),
            )
        }
        emojiBar.scrollTo(0, 0)
    }

    /**
     * The emoji dropdown: a search line, one category open at a time, and the
     * letters beneath to type a search. Search matches the Unicode names and a
     * few feelings (happy, sad, love), so you can find an emoji by what you mean.
     */
    private fun buildEmojiPage() {
        emojiPage.orientation = VERTICAL
        val top = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(px(4f), px(4f), px(4f), px(2f))
            addView(
                emojiSearch.apply {
                    textSize = 14f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER_VERTICAL
                    background = rounded(R.color.raised, 12f, R.color.line_strong)
                    setPadding(px(12f), 0, px(12f), 0)
                },
                LayoutParams(0, px(32f), 1f).apply { marginEnd = px(6f) },
            )
            addView(
                stylePill(TextView(context)) { showPage(Page.KEYS) }.apply { text = context.getString(R.string.abc) },
                LayoutParams(LayoutParams.WRAP_CONTENT, px(32f)),
            )
        }
        emojiPage.addView(top, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))

        emojiList.orientation = VERTICAL
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(emojiList)
        }
        emojiPage.addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, px(112f)))

        for (line in listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")) {
            val inset = if (line == "asdfghjkl") 0.5f else 0f
            emojiPage.addView(
                row(line.map { c -> key(c.toString(), panel = true, textSize = 16f) { appendSearch(c.toString()) } }, inset = inset, height = 34f),
            )
        }
        emojiPage.addView(
            row(
                height = 34f,
                items = listOf(
                    key("", weight = 1.2f, dark = true, icon = R.drawable.ic_globe, description = context.getString(R.string.switch_keyboard), panel = true) {
                        keys.nextKeyboard()
                    },
                    key(context.getString(R.string.space), weight = 4.2f, textSize = 13f, soft = true, panel = true) { appendSearch(" ") },
                    key("", weight = 1.4f, dark = true, icon = R.drawable.ic_delete, description = "Delete", kind = Kind.DELETE, panel = true) {
                        backspaceSearch()
                    },
                ),
            ),
        )
        renderEmoji()
    }

    private fun appendSearch(s: String) {
        emojiQuery += s
        renderEmoji()
    }

    private fun backspaceSearch() {
        if (emojiQuery.isEmpty()) return
        emojiQuery = emojiQuery.dropLast(1)
        renderEmoji()
    }

    /** Redraw the dropdown: the matches while searching, otherwise the categories. */
    private fun renderEmoji() {
        val empty = emojiQuery.isEmpty()
        emojiSearch.text = if (empty) context.getString(R.string.emoji_search) else emojiQuery
        emojiSearch.setTextColor(color(if (empty) R.color.soft else R.color.ink))
        emojiList.removeAllViews()
        if (!empty) {
            val hits = Emoji.search(emojiQuery)
            if (hits.isEmpty()) {
                emojiList.addView(
                    TextView(context).apply {
                        text = context.getString(R.string.emoji_none)
                        textSize = 13f
                        setTextColor(color(R.color.soft))
                        setPadding(px(10f), px(10f), px(10f), px(10f))
                    },
                )
            } else {
                emojiList.addView(emojiGrid(hits))
            }
            return
        }
        Emoji.groups.forEachIndexed { i, g ->
            emojiList.addView(categoryHeader(g, i))
            if (i == emojiOpen) emojiList.addView(emojiGrid(g.emojis))
        }
    }

    /** A dropdown line: tap to open its emoji, tap again to close. */
    private fun categoryHeader(g: Emoji.Group, i: Int): TextView = TextView(context).apply {
        text = "${g.icon}   ${g.name}   ${if (i == emojiOpen) "▴" else "▾"}"
        textSize = 14f
        setTextColor(color(R.color.ink))
        setPadding(px(10f), px(8f), px(10f), px(8f))
        setOnClickListener {
            buzz()
            emojiOpen = if (emojiOpen == i) -1 else i
            renderEmoji()
        }
    }

    /** Eight to a row, so a category reads as a grid, not a long list. */
    private fun emojiGrid(items: List<Emoji.E>): LinearLayout = LinearLayout(context).apply {
        orientation = VERTICAL
        setPadding(px(6f), 0, px(6f), px(6f))
        items.chunked(8).forEach { chunk ->
            val line = LinearLayout(context).apply { orientation = HORIZONTAL }
            for (e in chunk) {
                // No typeface set: the phone's own emoji font draws these.
                line.addView(
                    TextView(context).apply {
                        text = e.s
                        textSize = 24f
                        gravity = Gravity.CENTER
                        contentDescription = e.name
                        setOnClickListener {
                            buzz()
                            keys.text(e.s)
                        }
                    },
                    LayoutParams(0, px(40f), 1f),
                )
            }
            addView(line, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
    }

    /** Recent copies, newest first. Kept in memory only; the service supplies them. */
    fun setClips(list: List<String>) {
        clipRow.removeAllViews()
        val empty = list.isEmpty()
        clipHint.visibility = if (empty) VISIBLE else GONE
        clipScroll.visibility = if (empty) GONE else VISIBLE
        for (c in list) {
            clipRow.addView(
                TextView(context).apply {
                    text = c.replace('\n', ' ')
                    setTextColor(color(R.color.ink))
                    textSize = 14f
                    maxLines = 1
                    maxWidth = px(180f)
                    ellipsize = TextUtils.TruncateAt.END
                    gravity = Gravity.CENTER_VERTICAL
                    background = rounded(R.color.raised, 12f, R.color.line_strong)
                    setPadding(px(12f), 0, px(12f), 0)
                    setOnClickListener {
                        buzz()
                        keys.text(c)
                    }
                },
                LayoutParams(LayoutParams.WRAP_CONTENT, px(36f)).apply { marginEnd = px(6f) },
            )
        }
    }

    /** A small rounded text control in the strip and on the panels. */
    private fun stylePill(v: TextView, onTap: () -> Unit): TextView = v.apply {
        setTextColor(color(R.color.ink))
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        background = rounded(R.color.raised, 14f, R.color.line_strong)
        setPadding(px(12f), px(6f), px(12f), px(6f))
        setOnClickListener {
            buzz()
            onTap()
        }
    }

    /** Typeless-style: language and back at the top, one big mic, then globe, enter and delete. */
    private fun buildVoicePage() {
        voicePage.orientation = VERTICAL
        voicePage.gravity = Gravity.CENTER_HORIZONTAL
        val top = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(px(4f), px(4f), px(4f), 0)
            addView(
                stylePill(TextView(context)) { showPage(Page.KEYS) }.apply { text = context.getString(R.string.abc) },
                LayoutParams(LayoutParams.WRAP_CONTENT, px(32f)),
            )
            addView(View(context), LayoutParams(0, px(32f), 1f))
            addView(
                stylePill(voiceLang) { keys.language() },
                LayoutParams(LayoutParams.WRAP_CONTENT, px(32f)),
            )
        }
        voicePage.addView(top, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        voiceHint.apply {
            textSize = 14f
            setTextColor(color(R.color.soft))
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        voicePage.addView(voiceHint, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply { topMargin = px(6f) })
        voicePage.addView(
            bigMic,
            LayoutParams(px(220f), px(84f)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = px(8f)
                bottomMargin = px(8f)
            },
        )
        voicePage.addView(
            row(
                listOf(
                    key("", weight = 1.2f, dark = true, icon = R.drawable.ic_globe, description = context.getString(R.string.switch_keyboard), panel = true) {
                        keys.nextKeyboard()
                    },
                    key("", weight = 1.6f, dark = true, icon = enterIcon, description = "Enter", panel = true) { keys.enter() },
                    deleteKey(panel = true),
                ),
            ),
        )
        setListening(false)
    }

    /** Copy, cut, paste and select all act on the text field; recent copies tap in. */
    private fun buildClipPage() {
        clipPage.orientation = VERTICAL
        clipPage.addView(
            row(
                listOf(
                    key(context.getString(R.string.act_copy), weight = 1f, textSize = 14f, panel = true) { keys.clipboard(android.R.id.copy) },
                    key(context.getString(R.string.act_cut), weight = 1f, textSize = 14f, panel = true) { keys.clipboard(android.R.id.cut) },
                    key(context.getString(R.string.act_paste), weight = 1f, textSize = 14f, dark = true, panel = true) { keys.clipboard(android.R.id.paste) },
                    key(context.getString(R.string.act_select_all), weight = 1.4f, textSize = 14f, panel = true) { keys.clipboard(android.R.id.selectAll) },
                ),
            ),
        )
        clipHint.apply {
            text = context.getString(R.string.clip_empty)
            textSize = 13f
            setTextColor(color(R.color.soft))
            gravity = Gravity.CENTER
        }
        clipPage.addView(clipHint, LayoutParams(LayoutParams.MATCH_PARENT, px(56f)))
        clipRow.orientation = HORIZONTAL
        clipRow.gravity = Gravity.CENTER_VERTICAL
        clipRow.setPadding(px(4f), 0, px(4f), 0)
        clipScroll.isHorizontalScrollBarEnabled = false
        clipScroll.addView(clipRow)
        clipPage.addView(clipScroll, LayoutParams(LayoutParams.MATCH_PARENT, px(56f)))
        clipPage.addView(
            row(
                listOf(
                    key(context.getString(R.string.abc), weight = 1.4f, dark = true, textSize = 14f, panel = true) { showPage(Page.KEYS) },
                    key("", weight = 1f, dark = true, icon = R.drawable.ic_globe, description = context.getString(R.string.switch_keyboard), panel = true) {
                        keys.nextKeyboard()
                    },
                    deleteKey(panel = true),
                ),
            ),
        )
        setClips(emptyList())
    }

    /** Straight to the vibrator, on touch down: no waiting on the view system. */
    private fun buzz() = haptics.tap(this)
}
