package com.prismkeyboard.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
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
 * The GIF shortcut is a placeholder: real GIF insertion depends on the app you
 * are typing in (most chat apps expose their own GIF picker). Prism keeps the
 * shortcut consistent so the toolbar is always complete.
 */
class GifPopup(
    private val context: Context,
    private val anchor: View
) : PopupWindow(context) {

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
            setPadding(24, 24, 24, 24)

            val title = TextView(context).apply {
                text = "GIF"
                setTextColor(Color.WHITE)
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 20f,
                    context.resources.displayMetrics)
                setTypeface(null, android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 12)
            }

            val body = TextView(context).apply {
                text = "GIF insertion is handled by the app you are typing in " +
                    "(open its GIF picker from the emoji/GIF button there)."
                setTextColor(0xFFC9C9D2.toInt())
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f,
                    context.resources.displayMetrics)
                gravity = Gravity.CENTER
            }

            val ok = Button(context).apply {
                text = "Got it"
                setTextColor(0xFF7C5CFF.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setBackgroundResource(0)
                setPadding(0, 16, 0, 0)
                setGravity(Gravity.CENTER)
                setOnClickListener { dismiss() }
            }

            addView(title)
            addView(body)
            addView(ok)
        }

        setContentView(root)
    }

    fun present() {
        val content = contentView
        val maxW = (anchor.width * 0.85).toInt()
        content.measure(
            View.MeasureSpec.makeMeasureSpec(maxW, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val pw = content.measuredWidth.coerceAtMost(maxW)
        val ph = content.measuredHeight
        width = pw
        height = ph
        showAsDropDown(anchor, (anchor.width - pw) / 2, -ph - 10)
    }
}
