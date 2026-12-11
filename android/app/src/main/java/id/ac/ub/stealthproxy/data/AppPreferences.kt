package id.ac.ub.stealthproxy.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class AppPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var hideNotice: Boolean
        get() = prefs.getBoolean(KEY_HIDE_NOTICE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_HIDE_NOTICE, value).apply()
        }

    var tutorialPromptShown: Boolean
        get() = prefs.getBoolean(KEY_TUTORIAL_PROMPT_SHOWN, false)
        set(value) {
            prefs.edit().putBoolean(KEY_TUTORIAL_PROMPT_SHOWN, value).apply()
        }

    var configSavedAt: Long
        get() = prefs.getLong(KEY_CONFIG_SAVED_AT, 0L)
        set(value) {
            prefs.edit().putLong(KEY_CONFIG_SAVED_AT, value).apply()
        }

    var autoOpenBrone: Boolean
        get() = prefs.getBoolean(KEY_AUTO_OPEN_BRONE, false)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_OPEN_BRONE, value).apply()
        }

    fun remainingDays(nowMillis: Long = System.currentTimeMillis()): Int {
        if (configSavedAt <= 0L) return 0
        val elapsedDays = TimeUnit.MILLISECONDS.toDays((nowMillis - configSavedAt).coerceAtLeast(0L)).toInt()
        return (CONFIG_VALID_DAYS - elapsedDays).coerceIn(0, CONFIG_VALID_DAYS)
    }

    fun expiryDateFormatted(): String {
        if (configSavedAt <= 0L) return "-"
        val expiryMillis = configSavedAt + TimeUnit.DAYS.toMillis(CONFIG_VALID_DAYS.toLong())
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
        return fmt.format(Date(expiryMillis))
    }

    companion object {
        const val PREFS_NAME = "ub_stealth_brone_prefs"
        const val CONFIG_VALID_DAYS = 30

        private const val KEY_HIDE_NOTICE = "hide_notice"
        private const val KEY_TUTORIAL_PROMPT_SHOWN = "tutorial_prompt_shown"
        private const val KEY_CONFIG_SAVED_AT = "config_saved_at"
        private const val KEY_AUTO_OPEN_BRONE = "auto_open_brone"
    }
}
