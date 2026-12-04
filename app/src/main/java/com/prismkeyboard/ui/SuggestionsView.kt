package com.prismkeyboard.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import com.prismkeyboard.R
import com.prismkeyboard.settings.SettingsRepository
import com.prismkeyboard.KeyboardActionListener

/**
 * The suggestion strip shown above the keyboard. Tapping a chip commits the word.
 */
class SuggestionsView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    internal var listener: KeyboardActionListener? = context as? KeyboardActionListener

    private val words = mutableListOf<String>()
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val chipPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var pressedIndex: Int = -1

    private var textSizeSp = 16f
    private var chipColor = 0x99FFFFFF.toInt()
    private var chipPressedColor = 0xB2FFFFFF.toInt()
    private var labelColor = 0xFF1A1A1A.toInt()

    private var touchX = -1f
    private var touchY = -1f

    init {
        textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        applySettings()
        setWillNotDraw(false)
    }

    fun applySettings() {
        textSizeSp = SettingsRepository.getTextSizeSp(context) * 0.8f
        textPaint.textSize = textSizeSp * context.resources.displayMetrics.scaledDensity
        invalidate()
    }

    fun setSuggestions(suggestions: List<String>) {
        words.clear()
        words.addAll(suggestions.take(8))
        pressedIndex = -1
        touchX = -1f
        touchY = -1f
        invalidate()
    }

    fun clear() {
        words.clear()
        pressedIndex = -1
        invalidate()
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val h = 36f * context.resources.displayMetrics.density
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), h.toInt())
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (words.isEmpty()) return

        val w = width.toFloat()
        val h = height.toFloat()
        val dp = context.resources.displayMetrics.density
        val corner = 10f * dp
        textPaint.textSize = textSizeSp * context.resources.displayMetrics.scaledDensity

        var x = 12f * dp
        val gap = 8f * dp
        for (i in words.indices) {
            val word = words[i]
            val tw = textPaint.measureText(word)
            val chipW = tw + 24f * dp
            val chipH = h - 8f * dp
            val cy = 4f * dp

            val pressed = i == pressedIndex
            chipPaint.color = if (pressed) chipPressedColor else chipColor
            canvas.drawRoundRect(x, cy, x + chipW, cy + chipH, corner, corner, chipPaint)

            textPaint.color = labelColor
            val th = (textPaint.ascent() + textPaint.descent()) / 2
            canvas.drawText(word, x + 12f * dp, cy + chipH / 2 - th, textPaint)

            if (i == pressedIndex) {
                chipPaint.color = Color.WHITE
                chipPaint.alpha = 40
                canvas.drawRoundRect(x, cy, x + chipW, cy + chipH, corner, corner, chipPaint)
            }

            x += chipW + gap
            if (x > w) break
        }
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> {
                touchX = event.x
                touchY = event.y
                pressedIndex = hitChip(event.x, event.y)
                invalidate()
                return true
            }
            android.view.MotionEvent.ACTION_UP -> {
                val index = pressedIndex
                pressedIndex = -1
                touchX = -1f
                touchY = -1f
                invalidate()
                if (index != -1 && index < words.size) {
                    val word = words[index]
                    listener?.onSuggestionPicked(word)
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun hitChip(x: Float, y: Float): Int {
        if (words.isEmpty()) return -1
        val dp = context.resources.displayMetrics.density
        var cx = 12f * dp
        val gap = 8f * dp
        val h = height.toFloat()
        val chipH = h - 8f * dp
        val cy = 4f * dp
        textPaint.textSize = textSizeSp * context.resources.displayMetrics.scaledDensity
        for (i in words.indices) {
            val tw = textPaint.measureText(words[i])
            val chipW = tw + 24f * dp
            if (x >= cx && x <= cx + chipW && y >= cy && y <= cy + chipH) return i
            cx += chipW + gap
        }
        return -1
    }
}
