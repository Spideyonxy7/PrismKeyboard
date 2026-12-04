package com.prismkeyboard.calculator

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import com.prismkeyboard.R
import com.prismkeyboard.ui.GlassKeyboardView

/**
 * Real calculator popup opened straight from the keyboard toolbar.
 *
 * Supports + - * /, decimals, brackets and percent. History is kept locally
 * and results can be copied or inserted into the active text field.
 */
class CalculatorPopup(
    private val context: Context,
    private val anchor: GlassKeyboardView,
    private val onResult: (String) -> Unit
) : PopupWindow(context) {

    private val historyPrefs = context.getSharedPreferences("prism_calculator", Context.MODE_PRIVATE)
    private val history = mutableListOf<HistoryEntry>()

    private val expression = EditText(context).apply {
        hint = "2 + 3 * 4"
        setSingleLine(true)
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 20f,
            context.resources.displayMetrics)
        setPadding(20, 16, 20, 16)
        setTextColor(Color.WHITE)
        setHintTextColor(0xFF8E8E96.toInt())
        inputType = android.text.InputType.TYPE_CLASS_TEXT or
            android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        setBackgroundResource(R.drawable.calc_input_bg)
    }

    private val resultView = TextView(context).apply {
        gravity = Gravity.CENTER_VERTICAL or Gravity.END
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 30f,
            context.resources.displayMetrics)
        setPadding(20, 8, 24, 8)
        setTextColor(0xFF7C5CFF.toInt())
        setText("= 0")
    }

    private val historyContainer = LinearLayout(context).apply {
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
            setPadding(16, 16, 16, 16)
            setBackgroundResource(R.drawable.calc_panel_bg)
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, 12)
            addView(expression)
            addView(resultView)
        }
        root.addView(header)

        val historyLabel = TextView(context).apply {
            text = "History"
            setTextColor(0xFF8E8E96.toInt())
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12f,
                context.resources.displayMetrics)
            setPadding(0, 16, 0, 8)
        }
        root.addView(historyLabel)

        val historyScroll = ScrollView(context).apply {
            addView(historyContainer)
            setPadding(0, 0, 0, 12)
        }
        root.addView(historyScroll)

        root.addView(makeButtonGrid())

        val bottom = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            val copy = button("Copy") {
                copyResult()
            }
            val insert = button("Insert") {
                onResult(resultText())
                dismiss()
            }
            addView(copy)
            addView(insert)
        }
        root.addView(bottom)

        setContentView(root)

        expression.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                evaluateLive()
            }
        })

        loadHistory()
        refreshHistory()
    }

    private fun show() {
        val content = contentView
        val maxH = (anchor.height * 0.85).toInt()
        content.measure(
            View.MeasureSpec.makeMeasureSpec((anchor.width * 0.96).toInt(), View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(maxH, View.MeasureSpec.AT_MOST)
        )
        val pw = content.measuredWidth.coerceAtMost(anchor.width)
        val ph = content.measuredHeight.coerceAtMost(maxH)
        width = pw
        height = ph
        showAsDropDown(anchor, (anchor.width - pw) / 2, -ph - 10)
    }

    /** Call from the keyboard view to make the popup visible. */
    fun present() {
        show()
    }

    private fun evaluateLive() {
        val expr = expression.text.toString().trim()
        val res = ExpressionEvaluator.evaluate(expr)
        resultView.text = if (res.error != null) "= Error" else "= ${format(res.value!!)}"
    }

    private fun resultText(): String {
        val res = ExpressionEvaluator.evaluate(expression.text.toString())
        return if (res.error != null) "0" else format(res.value!!)
    }

    private fun format(v: Double): String {
        return if (v == v.toInt().toDouble()) v.toInt().toString() else v.toString()
    }

    private fun copyResult() {
        val text = resultText()
        (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
            .setPrimaryClip(android.content.ClipData.newPlainText("calculator", text))
        addHistoryEntry(expression.text.toString(), text)
        evaluateLive()
    }

    private fun addHistoryEntry(expr: String, result: String) {
        if (expr.isBlank()) return
        history.removeIf { it.expr == expr }
        history.add(0, HistoryEntry(System.currentTimeMillis(), expr, result))
        if (history.size > 30) history.removeLast()
        saveHistory()
        refreshHistory()
    }

    private fun makeButtonGrid(): LinearLayout {
        val grid = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        val rows = listOf(
            listOf("C", "⌫", "%", "("),
            listOf(")", "7", "8", "9", "/"),
            listOf("4", "5", "6", "*"),
            listOf("1", "2", "3", "-"),
            listOf("0", ".", "=", "+")
        )
        for (row in rows) {
            val line = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                weightSum = row.size.toFloat()
            }
            for (label in row) {
                line.addView(button(label) {
                    onKey(label)
                })
            }
            grid.addView(line)
        }
        return grid
    }

    private fun onKey(label: String) {
        when (label) {
            "C" -> expression.setText("")
            "⌫" -> {
                val t = expression.text.toString()
                if (t.isNotEmpty()) {
                    expression.setText(t.dropLast(1))
                    expression.setSelection(expression.text.length)
                }
            }
            "=" -> {
                val expr = expression.text.toString()
                val res = ExpressionEvaluator.evaluate(expr)
                if (res.error == null) {
                    val out = format(res.value!!)
                    expression.setText(out)
                    expression.setSelection(expression.text.length)
                    addHistoryEntry(expr, out)
                }
            }
            else -> {
                expression.append(label)
            }
        }
        evaluateLive()
    }

    private fun button(label: String, onClick: () -> Unit): Button {
        val b = Button(context).apply {
            text = label
            setTextColor(Color.WHITE)
            textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 18f,
                context.resources.displayMetrics)
            setPadding(0, 14, 0, 14)
            setBackgroundResource(R.drawable.calc_key_bg)
            if (label == "=" || label == "+" || label == "-" || label == "*" || label == "/" || label == "%") {
                setTextColor(0xFF7C5CFF.toInt())
            }
            setOnClickListener { onClick() }
        }
        val params = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        params.setMargins(6, 6, 6, 6)
        b.layoutParams = params
        return b
    }

    private fun loadHistory() {
        history.clear()
        val raw = historyPrefs.getString("calc_history", "") ?: ""
        for (line in raw.split("\n").filter { it.isNotEmpty() }) {
            val parts = line.split("|", limit = 3)
            if (parts.size == 3) {
                history.add(HistoryEntry(parts[0].toLongOrNull() ?: 0, parts[1], parts[2]))
            }
        }
    }

    private fun saveHistory() {
        val lines = history.map { "${it.timestamp}|${it.expr}|${it.result}" }
        historyPrefs.edit().putString("calc_history", lines.joinToString("\n")).apply()
    }

    private fun refreshHistory() {
        historyContainer.removeAllViews()
        for (entry in history) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(12, 8, 12, 8)
            }
            val text = TextView(context).apply {
                text = "${entry.expr} = ${entry.result}"
                setTextColor(Color.WHITE)
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 14f,
                    context.resources.displayMetrics)
            }
            val del = Button(context).apply {
                setText("✕")
                setTextColor(0xFF8E8E96.toInt())
                textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f,
                    context.resources.displayMetrics)
                setBackgroundResource(0)
                setPadding(8, 0, 8, 0)
                setOnClickListener {
                    history.remove(entry)
                    saveHistory()
                    refreshHistory()
                }
            }
            row.addView(text)
            row.addView(del)
            row.setOnClickListener {
                expression.setText(entry.expr)
                expression.setSelection(expression.text.length)
                resultView.text = "= ${entry.result}"
                evaluateLive()
            }
            historyContainer.addView(row)
        }
    }

    private data class HistoryEntry(val timestamp: Long, val expr: String, val result: String)

    companion object {
        // Kicked off from GlassKeyboardView after construction.
        fun show(context: Context, anchor: GlassKeyboardView, onResult: (String) -> Unit) {
            CalculatorPopup(context, anchor, onResult).present()
        }
    }
}

// Note: "(" / ")" handling - see onKey: they are appended via the else branch.