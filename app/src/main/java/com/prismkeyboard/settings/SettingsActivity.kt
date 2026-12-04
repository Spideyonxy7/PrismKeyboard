package com.prismkeyboard.settings

import android.content.SharedPreferences
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceFragmentCompat
import com.prismkeyboard.R

/**
 * Premium settings application for Prism Keyboard. All values are persisted
 * locally in SharedPreferences and applied live to the keyboard.
 */
class SettingsActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        applyTheme(SettingsRepository.getTheme(this))
        super.onCreate(savedInstanceState)

        supportActionBar?.title = getString(R.string.settings_title)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        supportFragmentManager.beginTransaction()
            .replace(android.R.id.content, SettingsFragment())
            .commit()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun applyTheme(theme: String) {
        AppCompatDelegate.setDefaultNightMode(when (theme) {
            "dark" -> AppCompatDelegate.MODE_NIGHT_YES
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        })
    }

    /**
     * Proper public static nested Fragment with a public no-argument constructor.
     *
     * Its own SharedPreferences listener registration/cleanup is scoped to this
     * Fragment's lifecycle. All settings and theme-change behavior is preserved.
     */
    class SettingsFragment : PreferenceFragmentCompat() {

        private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null

        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)
        }

        override fun onResume() {
            super.onResume()
            val l = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == "theme") {
                    activity?.recreate()
                }
            }
            listener = l
            preferenceManager?.sharedPreferences?.registerOnSharedPreferenceChangeListener(l)
        }

        override fun onPause() {
            listener?.let {
                preferenceManager?.sharedPreferences?.unregisterOnSharedPreferenceChangeListener(it)
            }
            listener = null
            super.onPause()
        }
    }
}
