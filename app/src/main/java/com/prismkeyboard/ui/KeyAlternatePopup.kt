package com.prismkeyboard.ui

import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.PopupWindow
import com.prismkeyboard.R

/**
 * Popup shown above a key after long-press, listing its alternate characters.
 */
class KeyAlternatePopup internal constructor(
    context: Context,
    anchor: View,
    anchorRect: android.graphics.RectF,
    chars: List<Char>,
    private val onPick: (Char) -> Unit
) : PopupWindow(context) {

    private val picker = AlternatePickerView(context, chars) { ch ->
        onPick(ch)
        dismiss()
    }

    init {
        setContentView(picker)
        width = WindowManager.LayoutParams.WRAP_CONTENT
        height = WindowManager.LayoutParams.WRAP_CONTENT
        setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0))
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            elevation = 16f
        }
        isOutsideTouchable = true
        isFocusable = true

        val metrics = context.resources.displayMetrics
        val dp = metrics.density
        val colCount = 6
        val cell = 44f * dp
        val gap = 8f * dp
        val widthPx = colCount * cell + (colCount - 1) * gap + 32f * dp
        val rows = (chars.size + colCount - 1) / colCount
        val heightPx = rows * cell + (rows - 1) * gap + 32f * dp

        // Measure the picker so the popup knows its size.
        picker.measure(
            View.MeasureSpec.makeMeasureSpec(widthPx.toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(heightPx.toInt(), View.MeasureSpec.EXACTLY)
        )

        val x = (anchorRect.centerX() - picker.measuredWidth / 2f).toInt()
        val y = (anchorRect.top - picker.measuredHeight - 10f * dp).toInt()
        showAsDropDown(anchor, x, y)
    }

    private class AlternatePickerView(
        context: Context,
        private val charsList: List<Char>,
        private val onPick: (Char) -> Unit
    ) : View(context) {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        private val cellWidth: Float
        private val cellHeight: Float
        private var pressedIndex: Int = -1

        init {
            val metrics = resources.displayMetrics
            val dp = metrics.density
            val colCount = 6
            val gap = 8f * dp
            cellWidth = (44f * dp)
            cellHeight = (44f * dp)
            textPaint.textSize = 22f * dp
            textPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setWillNotDraw(false)
        }

        override fun onMeasure(widthSpec: Int, heightSpec: Int) {
            val metrics = resources.displayMetrics
            val dp = metrics.density
            val gap = 8f * dp
            val colCount = 6
            val w = colCount * cellWidth + (colCount - 1) * gap + 32f * dp
            val rows = (charsList.size + colCount - 1) / colCount
            val h = rows * cellHeight + (rows - 1) * gap + 32f * dp
            setMeasuredDimension(w.toInt(), h.toInt())
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val dp = resources.displayMetrics.density
            val gap = 8f * dp
            val colCount = 6
            val startX = 16f * dp
            val startY = 16f * dp
            val corner = 12f * dp

            paint.color = 0xFF2A2A33.toInt() // key face
            textPaint.color = Color.WHITE
            textPaint.textSize = 22f * dp

            for (i in charsList.indices) {
                val col = i % colCount
                val row = i / colCount
                val cx = startX + col * (cellWidth + gap)
                val cy = startY + row * (cellHeight + gap)
                val pressed = i == pressedIndex
                if (pressed) paint.color = 0xFF545460.toInt() else paint.color = 0xFF2A2A33.toInt()
                canvas.drawRoundRect(cx, cy, cx + cellWidth, cy + cellHeight, corner, corner, paint)
                val ch = charsList[i].toString()
                val tw = textPaint.measureText(ch)
                val th = (textPaint.ascent() + textPaint.descent()) / 2
                canvas.drawText(ch, cx + (cellWidth - tw) / 2, cy + (cellHeight - th) / 2, textPaint)
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val dp = resources.displayMetrics.density
            val gap = 8f * dp
            val colCount = 6
            val startX = 16f * dp
            val startY = 16f * dp
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                    var hit = -1
                    for (i in charsList.indices) {
                        val col = i % colCount
                        val row = i / colCount
                        val cx = startX + col * (cellWidth + gap)
                        val cy = startY + row * (cellHeight + gap)
                        if (event.x >= cx && event.x < cx + cellWidth && event.y >= cy && event.y < cy + cellHeight) {
                            hit = i
                            break
                        }
                    }
                    pressedIndex = hit
                    invalidate()
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    val hit = pressedIndex
                    pressedIndex = -1
                    invalidate()
                    if (hit != -1) onPick(charsList[hit])
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }
}
