package com.iprotator.app.data

import android.content.Context
import com.iprotator.app.vpn.Mode

class Settings(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var mode: Mode
        get() = runCatching { Mode.valueOf(prefs.getString(KEY_MODE, Mode.AUTO.name)!!) }
            .getOrDefault(Mode.AUTO)
        set(value) = prefs.edit().putString(KEY_MODE, value.name).apply()

    var intervalSeconds: Int
        get() = prefs.getInt(KEY_INTERVAL, DEFAULT_INTERVAL).coerceIn(MIN_INTERVAL, MAX_INTERVAL)
        set(value) = prefs.edit().putInt(KEY_INTERVAL, value.coerceIn(MIN_INTERVAL, MAX_INTERVAL)).apply()

    var lastServerId: String?
        get() = prefs.getString(KEY_LAST_SERVER, null)
        set(value) = prefs.edit().putString(KEY_LAST_SERVER, value).apply()

    companion object {
        const val DEFAULT_INTERVAL = 20
        const val MIN_INTERVAL = 5
        const val MAX_INTERVAL = 300

        private const val KEY_MODE = "mode"
        private const val KEY_INTERVAL = "interval_seconds"
        private const val KEY_LAST_SERVER = "last_server_id"
    }
}
