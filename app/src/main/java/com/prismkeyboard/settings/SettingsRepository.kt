package com.prismkeyboard.settings

import android.content.Context
import android.content.SharedPreferences

/**
 * Single source of truth for Prism Keyboard settings.
 *
 * Persisted in a shared preferences file so the settings activity and the
 * input method service (same package, same user id) read identical values.
 * All values are stored locally on the device - nothing leaves the device.
 */
object SettingsRepository {

    private const val PREFS_NAME = "prism_settings"

    private var prefs: SharedPreferences? = null
    private val listeners = mutableSetOf<SharedPreferences.OnSharedPreferenceChangeListener>()

    private val bridge = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        prefs?.let { p ->
            listeners.forEach { it.onSharedPreferenceChanged(p, key) }
        }
    }

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs?.registerOnSharedPreferenceChangeListener(bridge)
        }
    }

    /** Returns the live preferences instance (call init() first). */
    fun getPrefs(): SharedPreferences = prefs
        ?: error("SettingsRepository.init() must be called before reading settings")

    fun register(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        listeners.add(listener)
    }

    fun unregister(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        listeners.remove(listener)
    }

    // ---------- getters (each call passes an explicit context) ----------

    fun getTheme(context: Context): String =
        getPrefsSafe(context).getString(KEY_THEME, DEFAULT_THEME) ?: DEFAULT_THEME

    fun getBlurStrength(context: Context): Int =
        getPrefsSafe(context).getInt(KEY_BLUR_STRENGTH, DEFAULT_BLUR_STRENGTH)

    fun getBackgroundTransparency(context: Context): Int =
        getPrefsSafe(context).getInt(KEY_BG_TRANSPARENCY, DEFAULT_BG_TRANSPARENCY)

    fun getKeyTransparency(context: Context): Int =
        getPrefsSafe(context).getInt(KEY_KEY_TRANSPARENCY, DEFAULT_KEY_TRANSPARENCY)

    fun getCornerRadiusDp(context: Context): Int =
        getPrefsSafe(context).getInt(KEY_CORNER_RADIUS, DEFAULT_CORNER_RADIUS)

    fun getKeyboardHeightPercent(context: Context): Int =
        getPrefsSafe(context).getInt(KEY_KEYBOARD_HEIGHT, DEFAULT_KEYBOARD_HEIGHT)

    fun getKeySpacingDp(context: Context): Int =
        getPrefsSafe(context).getInt(KEY_KEY_SPACING, DEFAULT_KEY_SPACING)

    fun getTextSizeSp(context: Context): Int =
        getPrefsSafe(context).getInt(KEY_TEXT_SIZE, DEFAULT_TEXT_SIZE)

    fun isHapticEnabled(context: Context): Boolean =
        getPrefsSafe(context).getBoolean(KEY_HAPTIC, DEFAULT_HAPTIC)

    fun isSoundEnabled(context: Context): Boolean =
        getPrefsSafe(context).getBoolean(KEY_SOUND, DEFAULT_SOUND)

    fun isNumberRowEnabled(context: Context): Boolean =
        getPrefsSafe(context).getBoolean(KEY_NUMBER_ROW, DEFAULT_NUMBER_ROW)

    fun areSuggestionsEnabled(context: Context): Boolean =
        getPrefsSafe(context).getBoolean(KEY_SUGGESTIONS, DEFAULT_SUGGESTIONS)

    fun isClipboardHistoryEnabled(context: Context): Boolean =
        getPrefsSafe(context).getBoolean(KEY_CLIPBOARD_HISTORY, DEFAULT_CLIPBOARD_HISTORY)

    fun edit(context: Context): SharedPreferences.Editor =
        getPrefsSafe(context).edit()

    // ---------- internals ----------

    private fun getPrefsSafe(context: Context): SharedPreferences =
        prefs ?: context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Keys
    private const val KEY_THEME = "theme"
    private const val KEY_BLUR_STRENGTH = "blur_strength"
    private const val KEY_BG_TRANSPARENCY = "bg_transparency"
    private const val KEY_KEY_TRANSPARENCY = "key_transparency"
    private const val KEY_CORNER_RADIUS = "corner_radius"
    private const val KEY_KEYBOARD_HEIGHT = "keyboard_height"
    private const val KEY_KEY_SPACING = "key_spacing"
    private const val KEY_TEXT_SIZE = "text_size"
    private const val KEY_HAPTIC = "haptic"
    private const val KEY_SOUND = "sound"
    private const val KEY_NUMBER_ROW = "number_row"
    private const val KEY_SUGGESTIONS = "suggestions"
    private const val KEY_CLIPBOARD_HISTORY = "clipboard_history"

    // Defaults
    private const val DEFAULT_THEME = "system"
    private const val DEFAULT_BLUR_STRENGTH = 40
    private const val DEFAULT_BG_TRANSPARENCY = 20
    private const val DEFAULT_KEY_TRANSPARENCY = 35
    private const val DEFAULT_CORNER_RADIUS = 14
    private const val DEFAULT_KEYBOARD_HEIGHT = 90
    private const val DEFAULT_KEY_SPACING = 8
    private const val DEFAULT_TEXT_SIZE = 20
    private const val DEFAULT_HAPTIC = true
    private const val DEFAULT_SOUND = true
    private const val DEFAULT_NUMBER_ROW = true
    private const val DEFAULT_SUGGESTIONS = true
    private const val DEFAULT_CLIPBOARD_HISTORY = false
}
