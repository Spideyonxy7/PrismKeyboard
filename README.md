# Prism Keyboard

A complete, installable Android soft keyboard with a liquid-glass design,
built-in calculator, clipboard history, emoji picker, and a settings app.

## Features

**Design (liquid glass)**
- iOS-inspired frosted-glass keyboard with translucent rounded keys
- Real render-effect blur on Android 12+ (API 31); tinted-glass fallback on older releases
- Adjustable blur strength, background transparency, key transparency,
  key corner radius, keyboard height, key spacing and text size
- Glass highlights, soft shadows, smooth press animations
- Premium light and dark themes (or follow system)

**Keyboard**
- QWERTY layout with optional number row
- Shift, caps lock, backspace, enter, space
- Symbols layout and English/Hindi layout switching
- Long-press alternate characters (accents, symbols)
- Word suggestions and basic autocorrection
- Haptic feedback and key sound (toggleable)
- Works in any app (standard Android InputMethodService)

**Smart toolbar** (opened straight from the keyboard)
- Calculator, clipboard, emoji, GIF shortcut, language, settings, voice typing

**Calculator** (real expression evaluator, not a mockup)
- + − × ÷, decimals, brackets, percent
- Live result, calculation history, clear/delete, copy result,
  insert result into the active text field

**Clipboard** (local, opt-in, respects platform privacy)
- Clipboard history, pin entries, delete entries, one-tap insertion
- Stored in the app's private SharedPreferences only; nothing leaves the device

**Settings app**
- Blur strength (0–100), background/key transparency, corner radius,
  keyboard height, key spacing, text size, light/dark mode,
  haptic, sound, number row, word suggestions — all persisted

**Privacy**
- No internet permission. No analytics, no ads.
- Nothing you type is stored, logged, or transmitted. All processing is local.

## Requirements

- Android 7.0 (API 24) or later; tested on Android 12–16
- The "Vibrate" permission is requested at install time (normal permission)
- To use voice input, the device must have a voice recognizer installed

## Installation

### From GitHub Actions (recommended)

1. Go to the **Actions** tab of this repository.
2. Select the **Build Prism Keyboard** workflow and run it (or wait for the push build).
3. Download the `prism-keyboard-debug-apk` artifact (`app-debug.apk`).
4. Copy the APK to your phone and open it to install.
   - Enable "Install unknown apps" for your browser/file manager when prompted.
5. Open **Prism Keyboard** from the app drawer.
   - The settings app opens. Configure theme, blur, haptics, etc.
6. Enable the keyboard: **Settings → System → Languages & input → On-screen keyboard → Prism Keyboard** (on).
   - On Android 12+: **Settings → System → Languages & input → Virtual keyboard → Prism Keyboard**.
7. Switch to it while typing: tap the keyboard icon in the navigation bar (or long-press the space bar on some apps) and choose **Prism Keyboard**.

### Building from source

```bash
git clone <repository-url>
cd Keyboard
# Requires the Android SDK (ANDROID_HOME) and a JDK 17.
./gradlew assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.

### Granting clipboard history (optional)

Clipboard history is opt-in. Turn it on in **Settings → Behavior → Clipboard history**.
On Android 12+, reading the clipboard shows a system toast — this is platform
behavior and cannot be suppressed by apps.

## Project structure

```
app/src/main/AndroidManifest.xml        # IME service + settings activity registration
app/src/main/res/xml/method.xml         # IME metadata (English & Hindi subtypes)
app/src/main/res/xml/preferences.xml    # Settings screen
app/src/main/java/com/prismkeyboard/PrismKeyboardService.kt   # InputMethodService
app/src/main/java/com/prismkeyboard/ui/GlassKeyboardView.kt   # Liquid-glass keyboard view
app/src/main/java/com/prismkeyboard/settings/SettingsActivity.kt
app/src/main/java/com/prismkeyboard/calculator/               # Expression evaluator + popup
app/src/main/java/com/prismkeyboard/clipboard/                # Local clipboard history
app/src/main/java/com/prismkeyboard/emoji/EmojiPopup.kt
.github/workflows/build.yml             # CI: debug APK build + artifact upload
```

## Limitations

- The GIF toolbar button is a shortcut placeholder: real GIF insertion is handled
  by the app you are typing in (most chat apps expose their own GIF picker).
- True cross-window background blur is not available via public Android APIs;
  on Android 12+ a RenderEffect blur is applied, on older releases a
  tinted-glass fallback is used.
- Local APK builds require an x86_64 host with the Android SDK (AAPT2); this
  repository is verified through GitHub Actions on ubuntu-latest runners.

## License

MIT — see LICENSE if added. No analytics, no ads, no tracking.
