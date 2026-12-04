package com.prismkeyboard.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.*
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import com.prismkeyboard.KeyboardActionListener
import com.prismkeyboard.R
import com.prismkeyboard.calculator.CalculatorPopup
import com.prismkeyboard.clipboard.ClipboardHistory
import com.prismkeyboard.clipboard.ClipboardPopup
import com.prismkeyboard.emoji.EmojiPopup
import com.prismkeyboard.settings.SettingsRepository
import java.util.Locale
import kotlin.math.ceil

/**
 * The Prism Keyboard view.
 *
 * Liquid-glass appearance: translucent rounded keys, glossy highlight, soft
 * shadow and an optional real render-effect blur on Android 12 (API 31+) with
 * a tinted-glass fallback on older releases. Everything is drawn with Canvas -
 * no images, no web view, no network.
 */
class GlassKeyboardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    companion object {
        const val CODE_SHIFT = -1
        const val CODE_CAPS = -2
        const val CODE_BACKSPACE = -3
        const val CODE_ENTER = -4
        const val CODE_SPACE = -5
        const val CODE_SYMBOLS = -6
        const val CODE_ABC = -7
        const val CODE_LANGUAGE = -8

        private const val LONG_PRESS_DELAY_MS = 550L
        private const val DOUBLE_TAP_SHIFT_MS = 400L
        private const val FADE_DURATION_MS = 300L
        private const val PRESS_DECAY_MS = 150L
    }

    internal var listener: KeyboardActionListener? = context as? KeyboardActionListener

    // Paints ---------------------------------------------------------------
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        alpha = 90
    }
    private val borderPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    // Settings -------------------------------------------------------------
    private var themeMode = "system"
    private var blurStrength = 40
    private var bgTransparency = 20
    private var keyTransparency = 35
    private var cornerRadiusDp = 14
    private var heightPercent = 90
    private var keySpacingDp = 8
    private var textSizeSp = 20
    private var numberRow = true

    private var isDark = false

    // Derived colors
    private var surfaceColor = 0
    private var keyFaceColor = 0
    private var keyFacePressedColor = 0
    private var keyFaceDarker = 0
    private var highlightStart = 0
    private var highlightEnd = 0
    private var borderColor = 0
    private var shadowColor = 0
    private var labelColor = 0
    private var labelColorSpecial = 0

    // Layout ---------------------------------------------------------------
    private var mode: Mode = Mode.ABC
    private var shift = false
    private var caps = false

    private val rows = mutableListOf<List<KeyState>>()
    private val keyRects = mutableListOf<RectF>()
    private var rowHeight = 0f
    private var toolbarHeight = 0f
    private var keysTop = 0f

    // Touch state
    private var pressedKey: KeyState? = null
    private var pressStartTime = 0L
    private var longPressRunnable: Runnable? = null
    private var lastShiftTap = 0L
    private var toolbarPressedIndex: Int = -1

    // Animation
    private var fadeStart = 0L
    private var fadeAnimating = false

    // Popups
    private var alternatePopup: KeyAlternatePopup? = null
    private var calculatorPopup: CalculatorPopup? = null
    private var clipboardPopup: ClipboardPopup? = null
    private var emojiPopup: EmojiPopup? = null
    private var gifPopup: GifPopup? = null

    private val dp: Float
    private val sp: Float

    private data class KeySpec(
        val code: Int,
        val label: String,
        val alternates: String = "",
        val weight: Float = 1f
    )

    private class KeyState(val spec: KeySpec) {
        val rect = RectF()
        var pressed = false
    }

    enum class Mode { ABC, SYMBOLS, HINDI }

    init {
        val metrics = context.resources.displayMetrics
        dp = metrics.density
        sp = metrics.scaledDensity
        toolbarHeight = 44f * dp
        applySettings()
        setWillNotDraw(false)
        isFocusable = true
        setFocusableInTouchMode(true)
    }

    // ====================================================================
    // Settings
    // ====================================================================

    fun applySettings() {
        themeMode = SettingsRepository.getTheme(context)
        blurStrength = SettingsRepository.getBlurStrength(context)
        bgTransparency = SettingsRepository.getBackgroundTransparency(context)
        keyTransparency = SettingsRepository.getKeyTransparency(context)
        cornerRadiusDp = SettingsRepository.getCornerRadiusDp(context)
        heightPercent = SettingsRepository.getKeyboardHeightPercent(context)
        keySpacingDp = SettingsRepository.getKeySpacingDp(context)
        textSizeSp = SettingsRepository.getTextSizeSp(context)
        numberRow = SettingsRepository.isNumberRowEnabled(context)
        isDark = resolveDarkTheme()

        surfaceColor = withAlpha(resolveColor(R.color.glass_surface), 1f - bgTransparency / 100f)
        keyFaceColor = withAlpha(resolveColor(R.color.key_face), 1f - keyTransparency / 100f)
        keyFacePressedColor = withAlpha(
            resolveColor(R.color.key_face_pressed),
            1f - keyTransparency / 100f
        )
        keyFaceDarker = darker(keyFaceColor, 0.80f)
        highlightStart = 0x99FFFFFF.toInt()
        highlightEnd = 0x00FFFFFF.toInt()
        borderColor = resolveColor(R.color.glass_border)
        shadowColor = resolveColor(R.color.glass_shadow)
        labelColor = resolveColor(R.color.key_label)
        labelColorSpecial = resolveColor(R.color.key_label_special)

        applyBlur()
        textPaint.textSize = textSizeSp * sp
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)

        invalidate()
        requestRebuildLayout()
    }

    private fun requestRebuildLayout() {
        if (width > 0 && height > 0) {
            rebuildLayout()
        } else {
            post { rebuildLayout() }
        }
    }

    private fun resolveDarkTheme(): Boolean {
        return when (themeMode) {
            "dark" -> true
            "light" -> false
            else -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
    }

    private fun resolveColor(id: Int): Int =
        context.resources.getColor(id, null)

    private fun withAlpha(color: Int, alpha: Float): Int {
        val a = ((Color.alpha(color) * alpha).coerceIn(0f, 255f)).toInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }

    private fun darker(color: Int, factor: Float): Int {
        return Color.argb(
            Color.alpha(color),
            (Color.red(color) * factor).coerceIn(0f, 255f).toInt(),
            (Color.green(color) * factor).coerceIn(0f, 255f).toInt(),
            (Color.blue(color) * factor).coerceIn(0f, 255f).toInt()
        )
    }

    private fun applyBlur() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurStrength > 0) {
            val radius = (blurStrength / 100f) * 24f
            setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
        } else {
            setRenderEffect(null)
        }
    }

    // ====================================================================
    // Layout
    // ====================================================================

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        super.onMeasure(widthSpec, heightSpec)
        val w = MeasureSpec.getSize(widthSpec)
        val h = MeasureSpec.getSize(heightSpec)
        setMeasuredDimension(w, h)
        if (w > 0 && h > 0) rebuildLayout()
    }

    private fun rebuildLayout() {
        val w = (width - paddingLeft - paddingRight).coerceAtLeast(0).toFloat()
        val h = (height - paddingTop - paddingBottom).coerceAtLeast(0).toFloat()
        if (w <= 0f || h <= 0f) return

        val contentHeight = h * (heightPercent / 100f)
        val keysHeight = contentHeight - toolbarHeight
        val rowCount = 5
        val spacing = keySpacingDp * dp
        rowHeight = (keysHeight - spacing * (rowCount - 1)) / rowCount
        if (rowHeight <= 0f) return

        rows.clear()
        keyRects.clear()
        val specs = layoutSpecs()
        var y = toolbarHeight
        for (rowSpecs in specs) {
            val row = mutableListOf<KeyState>()
            val totalWeight = rowSpecs.fold(0f) { acc, spec -> acc + spec.weight }
            var x = paddingLeft.toFloat()
            for (spec in rowSpecs) {
                val keyW = (w - spacing * (rowSpecs.size - 1)) * spec.weight / totalWeight
                val ks = KeyState(spec)
                ks.rect.set(x, y, x + keyW, y + rowHeight)
                row.add(ks)
                keyRects.add(ks.rect)
                x += keyW + spacing
            }
            rows.add(row)
            y += rowHeight + spacing
        }
        invalidate()
    }

    private fun layoutSpecs(): List<List<KeySpec>> {
        val shiftLabel = if (caps) "CAPS" else "shift"
        return when (mode) {
            Mode.ABC -> {
                val rows = mutableListOf<List<KeySpec>>()
                if (numberRow) {
                    rows.add(('1'..'9').map { KeySpec(it.code.toInt(), it.toString()) } +
                        listOf(KeySpec(KeyEvent.KEYCODE_0, "0")))
                }
                rows.add(listOf(
                    spec('q'), spec('w'), spec('e'), spec('r'), spec('t'),
                    spec('y'), spec('u'), spec('i'), spec('o'), spec('p'),
                    KeySpec(CODE_BACKSPACE, "\u232B", weight = 1.25f)
                ))
                rows.add(listOf(
                    spec('a'), spec('s'), spec('d'), spec('f'), spec('g'),
                    spec('h'), spec('j'), spec('k'), spec('l'),
                    KeySpec(CODE_ENTER, "\u23CE", weight = 1.35f)
                ))
                rows.add(listOf(
                    KeySpec(CODE_SHIFT, shiftLabel, weight = 1.15f),
                    spec('z'), spec('x'), spec('c'), spec('v'), spec('b'),
                    spec('n'), spec('m'),
                    spec(','), spec('.'), spec('?'),
                    KeySpec(CODE_SYMBOLS, "123", weight = 1.25f)
                ))
                rows.add(listOf(
                    KeySpec(CODE_LANGUAGE, "\u21AA", weight = 1.0f),
                    KeySpec(CODE_SPACE, "", weight = 3.5f)
                ))
                rows
            }
            Mode.SYMBOLS -> {
                val rows = mutableListOf<List<KeySpec>>()
                rows.add(('1'..'9').map { KeySpec(it.code.toInt(), it.toString()) } +
                    listOf(KeySpec(KeyEvent.KEYCODE_0, "0")))
                rows.add(listOf(
                    spec('-'), spec('/'), spec(';'), spec(':'),
                    spec('('), spec(')'), spec('$'), spec('&'),
                    spec('"'), spec('@')
                ))
                rows.add(listOf(
                    spec('.'), spec(','), spec('?'), spec('!'),
                    spec('\''), spec('¡'), spec('¿')
                ))
                rows.add(listOf(
                    spec('#'), spec('%'), spec('^'), spec('*'),
                    spec('+'), spec('='), spec('_'), spec('\\')
                ))
                rows.add(listOf(
                    KeySpec(CODE_ABC, "ABC", weight = 1.5f),
                    KeySpec(CODE_SPACE, "", weight = 3f),
                    KeySpec(CODE_ENTER, "\u23CE", weight = 1.5f)
                ))
                rows
            }
            Mode.HINDI -> {
                val rows = mutableListOf<List<KeySpec>>()
                rows.add(listOf(
                    key('\u0905'), key('\u0906'), key('\u0907'), key('\u0908'),
                    key('\u0909'), key('\u090A')
                )) // अ आ इ ई उ ऊ
                rows.add(listOf(
                    key('\u090F'), key('\u0910'), key('\u0913'), key('\u0914'),
                    key('\u0902')
                )) // ए ऐ ओ औ अं
                rows.add(listOf(
                    key('\u0915'), key('\u0916'), key('\u0917'), key('\u0918'),
                    key('\u0919'), key('\u091A')
                )) // क ख ग घ ङ च
                rows.add(listOf(
                    key('\u091B'), key('\u091C'), key('\u091D'), key('\u091E'),
                    key('\u091F'), key('\u0920')
                )) // छ ज झ ञ ट ठ
                rows.add(listOf(
                    key('\u0921'), key('\u0922'), key('\u0923'), key('\u0924'),
                    key('\u0925'),
                    KeySpec(CODE_SPACE, "", weight = 2f),
                    KeySpec(CODE_ABC, "ABC", weight = 1.2f)
                )) // ड ढ ण त थ + space + ABC
                rows
            }
        }
    }

    private fun spec(ch: Char): KeySpec = KeySpec(ch.code.toInt(), ch.toString(), alternatesFor(ch))
    private fun key(ch: Char): KeySpec = KeySpec(ch.code.toInt(), ch.toString())

    // Alternate characters revealed by long-press on a key.
    private fun alternatesFor(ch: Char): String {
        return when (ch) {
            'a' -> "àáâãäåæā"
            'e' -> "éèêëēę"
            'i' -> "îïíìī"
            'o' -> "ôòóøōœ"
            'u' -> "ùúûüū"
            'n' -> "ñ"
            'c' -> "ç"
            's' -> "ß"
            'z' -> "ž"
            'y' -> "ÿ"
            'l' -> "ł"
            'd' -> "ð"
            'r' -> "ř"
            't' -> "ť"
            '1' -> "!¢"
            '2' -> "@€"
            '3' -> "#£"
            '4' -> "$¥"
            '5' -> "%"
            '6' -> "^&"
            '7' -> "*("
            '8' -> ")_"
            '9' -> "-+"
            '0' -> "=[]"
            else -> ""
        }
    }

    // ====================================================================
    // Drawing
    // ====================================================================

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        if (!fadeAnimating) {
            fadeAnimating = true
            fadeStart = System.currentTimeMillis()
            postInvalidateDelayed(16)
        }
        val anim = fadeAlpha()

        val w = width.toFloat()
        val h = height.toFloat()
        val corner = cornerRadiusDp * dp

        // Keyboard background surface (frosted glass)
        facePaint.color = surfaceColor
        canvas.drawRoundRect(0f, 0f, w, h, corner, corner, facePaint)

        // Toolbar band
        drawToolbar(canvas)

        // Keys (optional layer alpha while the keyboard fades in)
        val layer = if (anim < 1f) {
            canvas.saveLayer(null, facePaint.apply { alpha = (255 * anim).toInt() })
        } else 0
        for (row in rows) {
            for (key in row) {
                drawKey(canvas, key)
            }
        }
        if (anim < 1f) canvas.restoreToCount(layer)

        // Keep decaying the press visual
        if (pressedKey != null && System.currentTimeMillis() - pressStartTime < PRESS_DECAY_MS) {
            postInvalidateDelayed(16)
        }
    }

    private fun fadeAlpha(): Float {
        val elapsed = System.currentTimeMillis() - fadeStart
        return if (elapsed >= FADE_DURATION_MS) 1f else elapsed / FADE_DURATION_MS.toFloat()
    }

    private fun drawToolbar(canvas: Canvas) {
        val w = width.toFloat()
        val cell = w / 7f
        val bandH = toolbarHeight

        facePaint.color = withAlpha(surfaceColor, 0.55f)
        canvas.drawRect(0f, 0f, w, bandH, facePaint)

        val buttons = listOf(
            "\uD83D\uDCC2" to context.getString(R.string.desc_calculator),
            "\uD83D\uDCCB" to context.getString(R.string.desc_clipboard),
            "\uD83D\uDE00" to context.getString(R.string.desc_emoji),
            "GIF" to context.getString(R.string.desc_gif),
            "\uD83D\uDD10" to context.getString(R.string.desc_language),
            "\u2699\uFE0F" to context.getString(R.string.desc_settings),
            "\uD83C\uDF99" to context.getString(R.string.desc_voice)
        )

        textPaint.textSize = 12f * sp
        textPaint.typeface = Typeface.DEFAULT
        val emojiSize = 20f * sp

        for (indexed in buttons.withIndex()) {
            val index = indexed.index
            val (icon, label) = indexed.value
            val cx = (index + 0.5f) * cell
            val pressed = toolbarPressedIndex == index
            facePaint.color = if (pressed) resolveColor(R.color.colorAccent) else withAlpha(Color.WHITE, 0.10f)
            val r = bandH * 0.30f
            canvas.drawCircle(cx, bandH * 0.42f, r, facePaint)

            if (pressed) {
                facePaint.color = Color.WHITE
                facePaint.alpha = 60
                canvas.drawCircle(cx, bandH * 0.42f, r * 1.5f, facePaint)
            }

            // Icon
            textPaint.textSize = emojiSize
            textPaint.color = if (pressed) Color.WHITE else resolveColor(R.color.toolbar_tint)
            val iconWidth = textPaint.measureText(icon)
            canvas.drawText(icon, cx - iconWidth / 2, bandH * 0.42f + emojiSize / 2.5f, textPaint)

            // Label
            textPaint.textSize = 10f * sp
            textPaint.color = if (pressed) Color.WHITE else withAlpha(resolveColor(R.color.toolbar_tint), 0.7f)
            val labelWidth = textPaint.measureText(label)
            canvas.drawText(label, cx - labelWidth / 2, bandH * 0.80f, textPaint)
        }
    }

    private fun drawKey(canvas: Canvas, key: KeyState) {
        val r = key.rect
        val corner = cornerRadiusDp * dp
        val pressed = key.pressed

        // Shadow
        shadowPaint.color = shadowColor
        canvas.drawRoundRect(r.left + 1.5f, r.top + 1.5f, r.right + 1.5f, r.bottom + 4f,
            corner, corner, shadowPaint)

        // Face (subtle top-to-bottom glass gradient)
        val face = if (pressed) keyFacePressedColor else keyFaceColor
        val shader = LinearGradient(r.left, r.top, r.left, r.bottom, face, keyFaceDarker,
            Shader.TileMode.CLAMP)
        facePaint.color = face
        facePaint.shader = shader
        canvas.drawRoundRect(r, corner, corner, facePaint)

        // Glossy highlight across the top of the key
        val highlightTop = r.top + 1.5f
        val highlightBottom = r.top + r.height() * 0.42f
        val hShader = LinearGradient(r.left, highlightTop, r.left, highlightBottom,
            highlightStart, highlightEnd, Shader.TileMode.CLAMP)
        highlightPaint.shader = hShader
        canvas.drawRoundRect(r.left + 1f, highlightTop, r.right - 1f, highlightBottom,
            corner * 0.7f, corner * 0.7f, highlightPaint)

        // Border
        borderPaint.color = borderColor
        canvas.drawRoundRect(r, corner, corner, borderPaint)

        // Pressed ring
        if (pressed) {
            borderPaint.color = Color.WHITE
            borderPaint.alpha = 70
            borderPaint.strokeWidth = 2f
            canvas.drawRoundRect(r, corner, corner, borderPaint)
            borderPaint.strokeWidth = 1.2f
        }

        // Legend
        textPaint.textSize = textSizeSp * sp
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textPaint.color = if (key.spec.code in specialCodes) labelColorSpecial else labelColor
        val label = displayLabel(key)
        val textWidth = textPaint.measureText(label)
        val textHeight = (textPaint.ascent() + textPaint.descent()) / 2
        canvas.drawText(label, r.centerX() - textWidth / 2, r.centerY() - textHeight, textPaint)

        // Alternate-character hint (small dot bottom-right)
        if (key.spec.alternates.isNotEmpty()) {
            dotPaint.color = withAlpha(labelColor, 0.45f)
            val dotR = 3f * dp
            canvas.drawCircle(r.right - 7f * dp, r.bottom - 7f * dp, dotR, dotPaint)
        }
    }

    private val specialCodes = setOf(CODE_SHIFT, CODE_CAPS, CODE_BACKSPACE, CODE_ENTER,
        CODE_SYMBOLS, CODE_ABC, CODE_LANGUAGE)

    private fun displayLabel(key: KeyState): String {
        var label = key.spec.label
        if (label.isNotBlank() && (shift || caps)) {
            label = label.uppercase(Locale.getDefault())
        }
        return if (label.isBlank()) key.spec.code.toString() else label
    }

    // ====================================================================
    // Input
    // ====================================================================

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                dismissPopups()
                // Toolbar first
                if (y <= toolbarHeight) {
                    val index = ((x / (width.toFloat() / 7f)).coerceIn(0f, 6f)).toInt()
                    toolbarPressedIndex = index
                    pressStartTime = System.currentTimeMillis()
                    invalidate()
                    performToolbarAction(index)
                    return true
                }
                val key = findKey(x, y)
                pressedKey = key
                pressStartTime = System.currentTimeMillis()
                if (key != null) {
                    key.pressed = true
                    scheduleLongPress(key)
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val key = findKey(x, y)
                if (key != pressedKey) {
                    pressedKey?.pressed = false
                    pressedKey = key
                    key?.pressed = true
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                clearLongPress()
                val key = pressedKey
                pressedKey = null
                toolbarPressedIndex = -1
                val wasUp = event.actionMasked == MotionEvent.ACTION_UP
                if (key != null && wasUp && y > toolbarHeight && isInside(key, x, y)) {
                    onKeyTapped(key)
                }
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun findKey(x: Float, y: Float): KeyState? {
        for (row in rows) {
            for (key in row) {
                if (isInside(key, x, y)) return key
            }
        }
        return null
    }

    private fun isInside(key: KeyState, x: Float, y: Float): Boolean =
        key.rect.contains(x, y)

    private fun scheduleLongPress(key: KeyState) {
        clearLongPress()
        if (key.spec.alternates.isNotEmpty()) {
            longPressRunnable = Runnable { showAlternatePopup(key) }
            postDelayed(longPressRunnable, LONG_PRESS_DELAY_MS)
        }
    }

    private fun clearLongPress() {
        longPressRunnable?.let { removeCallbacks(it) }
        longPressRunnable = null
    }

    private fun onKeyTapped(key: KeyState) {
        when (key.spec.code) {
            CODE_SHIFT -> {
                val now = System.currentTimeMillis()
                if (shift && now - lastShiftTap < DOUBLE_TAP_SHIFT_MS) {
                    caps = !caps
                    listener?.onCapsLockPressed()
                } else {
                    shift = !shift
                    caps = false
                    listener?.onShiftPressed()
                }
                lastShiftTap = System.currentTimeMillis()
            }
            CODE_CAPS -> {
                caps = !caps
                shift = caps
                listener?.onCapsLockPressed()
            }
            CODE_BACKSPACE -> listener?.onBackspace()
            CODE_ENTER -> listener?.onEnter()
            CODE_SPACE -> listener?.onSpace()
            CODE_SYMBOLS -> {
                mode = Mode.SYMBOLS
                rebuildLayout()
                listener?.onModeSymbols()
            }
            CODE_ABC -> {
                mode = Mode.ABC
                rebuildLayout()
                listener?.onModeAbc()
            }
            CODE_LANGUAGE -> listener?.onLanguageSwitch()
            else -> {
                val ch = displayLabel(key).firstOrNull() ?: return
                listener?.onKeyChar(ch)
                if (shift && !caps) {
                    shift = false
                }
            }
        }
        invalidate()
    }

    // ====================================================================
    // Public actions (used by the service / popups)
    // ====================================================================

    fun setShift(shiftOn: Boolean) {
        shift = shiftOn
        if (shiftOn) caps = false
        invalidate()
    }

    fun setSymbols(symbols: Boolean) {
        mode = if (symbols) Mode.SYMBOLS else Mode.ABC
        rebuildLayout()
    }

    fun setHindi(hindi: Boolean) {
        mode = if (hindi) Mode.HINDI else Mode.ABC
        shift = false
        caps = false
        rebuildLayout()
    }

    fun resetState() {
        shift = false
        caps = false
        mode = Mode.ABC
        rebuildLayout()
    }

    fun showCalculator() {
        dismissPopups()
        calculatorPopup = CalculatorPopup(context, this) { text ->
            listener?.onCalculatorResult(text)
        }
        showPopupAbove(calculatorPopup!!)
    }

    fun showClipboard() {
        dismissPopups()
        clipboardPopup = ClipboardPopup(context, this) { text ->
            listener?.onInsertText(text)
        }
        showPopupAbove(clipboardPopup!!)
    }

    fun showEmoji() {
        dismissPopups()
        emojiPopup = EmojiPopup(context, this) { text ->
            listener?.onInsertText(text)
        }
        showPopupAbove(emojiPopup!!)
    }

    fun showGifInfo() {
        dismissPopups()
        gifPopup = GifPopup(context, this)
        showPopupAbove(gifPopup!!)
    }

    private fun showAlternatePopup(key: KeyState) {
        alternatePopup = KeyAlternatePopup(context, this, key.rect,
            key.spec.alternates.toList()) { ch ->
            onAlternatePicked(ch)
        }
    }

    private fun showPopupAbove(popup: PopupWindow) {
        val content = popup.contentView
        val maxW = (width * 0.95).toInt()
        val maxH = (height * 0.85).toInt()
        content.measure(
            View.MeasureSpec.makeMeasureSpec(maxW, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST)
        )
        val pw = content.measuredWidth.coerceAtMost(width)
        val ph = content.measuredHeight.coerceAtMost(maxH)
        popup.width = pw
        popup.height = ph
        popup.showAsDropDown(this, (width - pw) / 2, -ph - 8)
    }

    private fun dismissPopups() {
        alternatePopup?.dismiss()
        alternatePopup = null
        calculatorPopup?.dismiss()
        calculatorPopup = null
        clipboardPopup?.dismiss()
        clipboardPopup = null
        emojiPopup?.dismiss()
        emojiPopup = null
        gifPopup?.dismiss()
        gifPopup = null
    }

    private fun performToolbarAction(index: Int) {
        when (index) {
            0 -> showCalculator()
            1 -> showClipboard()
            2 -> showEmoji()
            3 -> showGifInfo()
            4 -> listener?.onLanguageSwitch()
            5 -> listener?.onSettings()
            6 -> listener?.onVoice()
        }
    }

    // Callback invoked by popups when a character/pick is chosen.
    internal fun onAlternatePicked(ch: Char) {
        listener?.onKeyChar(ch)
        if (shift && !caps) shift = false
        invalidate()
    }

}
