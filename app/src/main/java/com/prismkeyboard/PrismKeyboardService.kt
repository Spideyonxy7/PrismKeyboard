package com.prismkeyboard

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.Toast
import com.prismkeyboard.clipboard.ClipboardHistory
import com.prismkeyboard.settings.SettingsRepository
import com.prismkeyboard.settings.SettingsActivity
import com.prismkeyboard.ui.GlassKeyboardView
import com.prismkeyboard.ui.SuggestionsView

/**
 * Prism Keyboard - the input method service.
 *
 * The keyboard UI is drawn by [GlassKeyboardView]; this service owns the
 * [InputConnection], text state, autocorrection, haptics, sounds and popups.
 *
 * Privacy: nothing the user types is stored, logged, or transmitted.
 */
class PrismKeyboardService : InputMethodService(), KeyboardActionListener,
    SharedPreferences.OnSharedPreferenceChangeListener {

    private val handler = Handler(Looper.getMainLooper())
    private var toneGenerator: ToneGenerator? = null
    private var vibrator: Vibrator? = null
    private var clipboardManager: ClipboardManager? = null
    private var clipWatcher: ClipboardManager.OnPrimaryClipChangedListener? = null

    private lateinit var keyboardView: GlassKeyboardView
    private var suggestionsView: SuggestionsView? = null

    // Composing text state (current word being typed) - lives only in RAM.
    private var composing = ""
    private var composingLang = "en"

    override fun onCreate() {
        super.onCreate()
        SettingsRepository.init(this)
        ClipboardHistory.load(this)
        vibrator = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator?
        clipboardManager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager?
        updateClipboardWatcher()

    }

    override fun onDestroy() {
        SettingsRepository.getPrefs().unregisterOnSharedPreferenceChangeListener(this)
        toneGenerator?.release()
        toneGenerator = null
        super.onDestroy()
    }

    override fun onCreateInputView(): android.view.View {
        keyboardView = GlassKeyboardView(this, null)
        keyboardView.listener = this
        SettingsRepository.getPrefs().registerOnSharedPreferenceChangeListener(this)
        keyboardView.applySettings()
        return keyboardView
    }

    override fun onCreateCandidatesView(): android.view.View? {
        if (!SettingsRepository.areSuggestionsEnabled(this)) return null
        suggestionsView = SuggestionsView(this, null)
        suggestionsView?.listener = this
        return suggestionsView
    }

    override fun onStartInput(editorInfo: EditorInfo, restarting: Boolean) {
        super.onStartInput(editorInfo, restarting)
        composing = ""
        composingLang = "en"
        keyboardView.resetState()
        suggestionsView?.clear()
        keyboardView.applySettings()
    }

    override fun onSharedPreferenceChanged(prefs: SharedPreferences, key: String?) {
        keyboardView.applySettings()
        suggestionsView?.applySettings()
        if (key == "clipboard_history") {
            updateClipboardWatcher()
        }
    }

    private fun updateClipboardWatcher() {
        val enabled = SettingsRepository.isClipboardHistoryEnabled(this)
        if (enabled && clipWatcher == null) {
            clipWatcher = ClipboardManager.OnPrimaryClipChangedListener {
                val item = clipboardManager?.primaryClip?.getItemAt(0)
                val text = item?.text?.toString()
                if (text?.isNotBlank() == true) {
                    ClipboardHistory.add(this@PrismKeyboardService, text)
                }
            }
            clipboardManager?.addPrimaryClipChangedListener(clipWatcher)
        } else if (!enabled && clipWatcher != null) {
            clipboardManager?.removePrimaryClipChangedListener(clipWatcher)
            clipWatcher = null
        }
    }

    // ============ KeyboardActionListener ============

    override fun onKeyChar(char: Char) {
        val ic = currentInputConnection ?: return
        if (shiftActive && char.isLetter()) {
            ic.commitText(char.uppercase().toString(), 1)
            shiftActive = false
            keyboardView.setShift(false)
        } else {
            ic.commitText(char.toString(), 1)
        }
        composing += char
        suggestionsView?.setSuggestions(Dictionary.suggestionsFor(composing, composingLang))
        haptic(); sound()
    }

    override fun onKeyCode(code: Int) {
        // Reserved for special keys handled by dedicated callbacks.
    }

    override fun onShiftPressed() {
        shiftActive = !shiftActive
        capsLock = false
        keyboardView.setShift(shiftActive)
        haptic(); sound()
    }

    override fun onCapsLockPressed() {
        capsLock = !capsLock
        shiftActive = capsLock
        keyboardView.setShift(shiftActive)
        haptic(); sound()
    }

    override fun onBackspace() {
        val ic = currentInputConnection ?: return
        if (composing.isNotEmpty()) {
            ic.deleteSurroundingText(composing.length, 0)
            composing = composing.dropLast(1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
        suggestionsView?.setSuggestions(Dictionary.suggestionsFor(composing, composingLang))
        haptic(); sound()
    }

    override fun onDeleteWord() {
        val ic = currentInputConnection ?: return
        // Delete surrounding word backwards (basic implementation).
        var deleted = 0
        val before = ic.getTextBeforeCursor(20, 0) ?: return
        var i = before.length - 1
        while (i >= 0 && before[i].isWhitespace()) { i--; deleted++ }
        while (i >= 0 && !before[i].isWhitespace()) { i--; deleted++ }
        if (deleted > 0) ic.deleteSurroundingText(deleted, 0)
        composing = ""
        suggestionsView?.clear()
        haptic(); sound()
    }

    override fun onEnter() {
        commitText("\n")
        composing = ""
        suggestionsView?.clear()
        haptic(); sound()
    }

    override fun onSpace() {
        val ic = currentInputConnection ?: return
        // Basic autocorrection on space.
        if (composing.isNotEmpty() && SettingsRepository.areSuggestionsEnabled(this)) {
            val correction = Dictionary.autocorrect(composing, composingLang)
            if (correction != null) {
                ic.deleteSurroundingText(composing.length, 0)
                ic.commitText(correction, 1)
                ic.commitText(" ", 1)
                composing = ""
                suggestionsView?.clear()
                haptic(); sound()
                return
            }
        }
        ic.commitText(" ", 1)
        composing = ""
        suggestionsView?.clear()
        haptic(); sound()
    }

    override fun onSuggestionPicked(word: String) {
        val ic = currentInputConnection ?: return
        if (composing.isNotEmpty()) {
            ic.deleteSurroundingText(composing.length, 0)
            composing = ""
        }
        ic.commitText(word, 1)
        ic.commitText(" ", 1)
        suggestionsView?.clear()
        haptic(); sound()
    }

    override fun onModeSymbols() {
        keyboardView.setSymbols(true)
        haptic(); sound()
    }

    override fun onModeAbc() {
        keyboardView.setSymbols(false)
        haptic(); sound()
    }

    override fun onLanguageSwitch() {
        // Subtype switching APIs were removed in recent Android releases, so Prism
        // switches its internal layout instead (English <-> Hindi).
        composingLang = if (composingLang == "en") "hi" else "en"
        keyboardView.setHindi(composingLang == "hi")
        haptic(); sound()
    }

    override fun onCalculator() {
        keyboardView.showCalculator()
    }

    override fun onClipboard() {
        keyboardView.showClipboard()
    }

    override fun onEmoji() {
        keyboardView.showEmoji()
    }

    override fun onGif() {
        keyboardView.showGifInfo()
    }

    override fun onSettings() {
        val intent = Intent(this, SettingsActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Could not open settings", Toast.LENGTH_SHORT).show()
        }
        haptic(); sound()
    }

    override fun onVoice() {
        // Voice input is invoked by the system/assistant; Prism exposes the shortcut
        // button and informs the user.
        Toast.makeText(this, "Use the voice key on the system keyboard for voice typing", Toast.LENGTH_SHORT).show()
    }

    override fun onCalculatorResult(text: String) {
        commitText(text)
        haptic(); sound()
    }

    override fun onInsertText(text: String) {
        commitText(text)
        haptic(); sound()
    }

    override fun onAlternatePicked(char: Char) {
        onKeyChar(char)
    }

    // ============ helpers ============

    private var shiftActive = false
    private var capsLock = false

    fun isShifted(): Boolean = shiftActive || capsLock

    /** Commit text through the current input connection. */
    fun commitText(text: String) {
        currentInputConnection?.commitText(text, 1)
        composing = ""
        suggestionsView?.clear()
    }

    /** Play a subtle key click (if sound is enabled). */
    private fun sound() {
        if (!SettingsRepository.isSoundEnabled(this)) return
        try {
            toneGenerator ?: ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100).also { toneGenerator = it }
            toneGenerator?.startTone(ToneGenerator.TONE_DTMF_S, 40)
        } catch (_: Exception) {
            // Ignore audio failures.
        }
    }

    /** Haptic tick (if haptics are enabled). */
    private fun haptic() {
        if (!SettingsRepository.isHapticEnabled(this)) return
        try {
            val v = vibrator ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                v.vibrate(VibrationEffect.createOneShot(20, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                v.vibrate(20)
            }
        } catch (_: Exception) {
            // Ignore haptic failures.
        }
    }

    /** Testing-only injection point for the keyboard view (used by the view itself). */
    internal fun registerKeyboardView(view: GlassKeyboardView) {
        keyboardView = view
    }
}
