package com.prismkeyboard.emoji

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.GridLayout
import android.widget.PopupWindow
import com.prismkeyboard.R

/**
 * Emoji picker opened from the keyboard toolbar. Picking an emoji inserts it.
 */
class EmojiPopup(
    private val context: Context,
    private val anchor: View,
    private val onEmojiPicked: (String) -> Unit
) : PopupWindow(context) {

    private val emojis = listOf(
        "\uD83D\uDE00", "\uD83D\uDE02", "\uD83D\uDE0D", "\uD83D\uDE22", "\uD83D\uDE14",
        "\uD83D\uDE0E", "\uD83D\uDE0A", "\uD83D\uDE1C", "\uD83D\uDE2D", "\uD83D\uDE23",
        "\uD83D\uDE09", "\uD83D\uDE18", "\uD83D\uDE17", "\uD83D\uDE0B", "\uD83D\uDE2C",
        "\uD83D\uDE0F", "\uD83D\uDE12", "\uD83D\uDE2B", "\uD83D\uDE2A", "\uD83D\uDE25",
        "\uD83D\uDE2D", "\uD83D\uDE2E", "\uD83D\uDE15", "\uD83D\uDE16", "\uD83D\uDE24",
        "\uD83D\uDE21", "\uD83D\uDE19", "\uD83D\uDE1A", "\uD83D\uDE1D", "\uD83D\uDE1E",
        "\uD83D\uDE1F", "\uD83D\uDE01", "\uD83D\uDE04", "\uD83D\uDE05", "\uD83D\uDE06",
        "\uD83D\uDE07", "\uD83D\uDE08", "\uD83D\uDE0C", "\uD83D\uDE11", "\uD83D\uDE13",
        "\uD83D\uDE03", "\uD83D\uDE01"
    )

    init {
        setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
            elevation = 24f
        }
        isOutsideTouchable = true
        isFocusable = true

        val grid = GridLayout(context).apply {
            columnCount = 8
            setPadding(14, 14, 14, 14)
        }

        val dp = context.resources.displayMetrics.density
        val cell = 44f * dp

        for (emoji in emojis) {
            val b = Button(context).apply {
                text = emoji
                setTextColor(Color.WHITE)
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 20f,
                    context.resources.displayMetrics)
                setBackgroundResource(R.drawable.emoji_key_bg)
                setPadding(0, 8, 0, 8)
                setOnClickListener {
                    onEmojiPicked(emoji)
                    dismiss()
                }
            }
            val params = GridLayout.LayoutParams()
            params.width = cell.toInt()
            params.height = cell.toInt()
            params.setMargins(6, 6, 6, 6)
            grid.addView(b, params)
        }

        setContentView(grid)
    }

    fun present() {
        val content = contentView
        content.measure(
            View.MeasureSpec.makeMeasureSpec((anchor.width * 0.92).toInt(), View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val pw = content.measuredWidth.coerceAtMost(anchor.width)
        val ph = content.measuredHeight
        width = pw
        height = ph
        showAsDropDown(anchor, (anchor.width - pw) / 2, -ph - 10)
    }
}
