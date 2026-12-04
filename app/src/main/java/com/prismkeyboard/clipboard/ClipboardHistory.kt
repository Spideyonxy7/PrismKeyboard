package com.prismkeyboard.clipboard

import android.content.Context
import android.content.SharedPreferences
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Local clipboard history.
 *
 * Entries are stored only in the app's private SharedPreferences. Nothing is
 * transmitted off the device. History is opt-in and can be cleared anytime.
 */
data class ClipEntry(
    val id: Long,
    val text: String,
    val timestamp: Long,
    val pinned: Boolean
)

object ClipboardHistory {
    private const val PREFS = "prism_clipboard"
    private const val KEY = "entries_v1"
    private const val MAX_ENTRIES = 50

    private val entriesList = mutableListOf<ClipEntry>()

    val entries: List<ClipEntry>
        get() = entriesList

    fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, "") ?: ""
        val list = mutableListOf<ClipEntry>()
        for (line in raw.split("\n").filter { it.isNotEmpty() }) {
            val parts = line.split("|", limit = 3)
            if (parts.size == 3) {
                val id = parts[0].toLongOrNull() ?: System.currentTimeMillis()
                val pinned = parts[1] == "1"
                val text = URLDecoder.decode(parts[2], "UTF-8")
                list.add(ClipEntry(id, text, id, pinned))
            }
        }
        entriesList.clear()
        entriesList.addAll(list)
    }

    private fun save(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lines = entriesList.map {
            "${it.id}|${if (it.pinned) 1 else 0}|${URLEncoder.encode(it.text, "UTF-8")}"
        }
        prefs.edit().putString(KEY, lines.joinToString("\n")).apply()
    }

    /** Call this only when the user has opted into clipboard history. */
    fun add(context: Context, text: String) {
        if (text.isBlank()) return
        entriesList.removeIf { it.text == text }
        entriesList.add(0, ClipEntry(System.currentTimeMillis(), text, System.currentTimeMillis(), false))
        while (entriesList.size > MAX_ENTRIES) {
            entriesList.removeAt(entriesList.size - 1)
        }
        save(context)
    }

    fun pin(context: Context, id: Long) {
        entriesList.clear()
        entriesList.addAll(entriesList.map { if (it.id == id) it.copy(pinned = !it.pinned) else it })
        save(context)
    }

    fun delete(context: Context, id: Long) {
        entriesList.removeIf { it.id == id }
        save(context)
    }

    fun clearUnpinned(context: Context) {
        entriesList.retainAll { it.pinned }
        save(context)
    }
}
