package com.prismkeyboard

/**
 * Callback contract between the keyboard UI (views/popups) and the IME service.
 * The service owns the InputConnection; the views only report user gestures.
 */
interface KeyboardActionListener {
    fun onKeyChar(char: Char)
    fun onKeyCode(code: Int)
    fun onShiftPressed()
    fun onCapsLockPressed()
    fun onBackspace()
    fun onDeleteWord()
    fun onEnter()
    fun onSpace()
    fun onSuggestionPicked(word: String)
    fun onModeSymbols()
    fun onModeAbc()
    fun onLanguageSwitch()
    fun onCalculator()
    fun onClipboard()
    fun onEmoji()
    fun onGif()
    fun onSettings()
    fun onVoice()
    fun onCalculatorResult(text: String)
    fun onInsertText(text: String)
    fun onAlternatePicked(char: Char)
}
