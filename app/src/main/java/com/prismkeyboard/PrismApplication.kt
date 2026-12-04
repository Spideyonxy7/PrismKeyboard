package com.prismkeyboard

import android.app.Application
import com.prismkeyboard.settings.SettingsRepository

/**
 * Prism Keyboard application.
 *
 * All typed text is processed locally and never stored, logged, or transmitted.
 */
class PrismApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        SettingsRepository.init(this)
    }
}
