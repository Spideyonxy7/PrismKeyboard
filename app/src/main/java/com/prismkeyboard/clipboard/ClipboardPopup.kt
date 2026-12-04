package com.prismkeyboard.clipboard

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import com.prismkeyboard.R

/**
 * Clipboard history popup: tap an entry to insert it, star to pin, ✕ to delete.
 */
class ClipboardPopup(
    private val context: Context,
    private val anchor: View,
    private val onItemPicked: (String) -> Unit
) : PopupWindow(context) {

    private val container = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
    }

    init {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            elevation = 24f
        }
        isOutsideTouchable = true
        isFocusable = true

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.clip_panel_bg)
            setPadding(16, 16, 16, 16)

            val title = TextView(context).apply {
                text = "Clipboard history"
                setTextColor(Color.WHITE)
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f,
                    context.resources.displayMetrics)
                setPadding(0, 0, 0, 12)
                setTypeface(null, android.graphics.Typeface.BOLD)
            }

            val scroll = android.widget.ScrollView(context).apply {
                addView(container)
                setPadding(0, 0, 0, 8)
            }

            val clear = Button(context).apply {
                text = "Clear unpinned"
                setTextColor(0xFF7C5CFF.toInt())
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f,
                    context.resources.displayMetrics)
                setBackgroundResource(0)
                setPadding(0, 8, 0, 0)
                setGravity(Gravity.END)
                setOnClickListener {
                    ClipboardHistory.clearUnpinned(context)
                    refresh()
                }
            }

            addView(title)
            addView(scroll)
            addView(clear)
        }

        setContentView(root)
        refresh()
    }

    fun present() {
        val content = contentView
        val maxH = (anchor.height * 0.8).toInt()
        content.measure(
            View.MeasureSpec.makeMeasureSpec((anchor.width * 0.92).toInt(), View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST)
        )
        val pw = content.measuredWidth.coerceAtMost(anchor.width)
        val ph = content.measuredHeight.coerceAtMost(maxH)
        width = pw
        height = ph
        showAsDropDown(anchor, (anchor.width - pw) / 2, -ph - 10)
    }

    private fun refresh() {
        container.removeAllViews()
        val entries = ClipboardHistory.entries
        if (entries.isEmpty()) {
            val empty = TextView(context).apply {
                text = "No history yet. Enable clipboard history in settings."
                setTextColor(0xFF8E8E96.toInt())
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f,
                    context.resources.displayMetrics)
                setPadding(0, 20, 0, 20)
                gravity = Gravity.CENTER
            }
            container.addView(empty)
            return
        }
        for (entry in entries) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(12, 10, 12, 10)
            }
            val snippet = entry.text.take(60).replace("\n", " ")
            val text = TextView(context).apply {
                this.text = snippet
                setTextColor(Color.WHITE)
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 15f,
                    context.resources.displayMetrics)
                setSingleLine(true)
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            val time = TextView(context).apply {
                this.text = DateFormat.format("hh:mm", entry.timestamp).toString()
                setTextColor(0xFF8E8E96.toInt())
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f,
                    context.resources.displayMetrics)
                setPadding(8, 0, 0, 0)
            }
            val star = Button(context).apply {
                setText(if (entry.pinned) "\u2605" else "\u2606")
                setTextColor(0xFF7C5CFF.toInt())
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f,
                    context.resources.displayMetrics)
                setBackgroundResource(0)
                setPadding(4, 0, 4, 0)
                setOnClickListener {
                    ClipboardHistory.pin(context, entry.id)
                    refresh()
                }
            }
            val del = Button(context).apply {
                setText("\u2715")
                setTextColor(0xFF8E8E96.toInt())
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f,
                    context.resources.displayMetrics)
                setBackgroundResource(0)
                setPadding(4, 0, 4, 0)
                setOnClickListener {
                    ClipboardHistory.delete(context, entry.id)
                    refresh()
                }
            }

            row.addView(text)
            row.addView(time)
            row.addView(star)
            row.addView(del)
            row.setOnClickListener {
                onItemPicked(entry.text)
                dismiss()
            }
            container.addView(row)
        }
    }
}
