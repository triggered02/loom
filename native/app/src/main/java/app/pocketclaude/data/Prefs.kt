package app.pocketclaude.data

import android.content.Context
import android.content.SharedPreferences

/** Server URL + bearer token live only on this device. */
class Prefs(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("pocket_claude", Context.MODE_PRIVATE)

    var server: String
        get() = prefs.getString(KEY_SERVER, DEFAULT_SERVER)?.ifBlank { DEFAULT_SERVER } ?: DEFAULT_SERVER
        set(value) {
            prefs.edit().putString(KEY_SERVER, value.trim().trimEnd('/')).apply()
        }

    var token: String
        get() = prefs.getString(KEY_TOKEN, "").orEmpty()
        set(value) {
            prefs.edit().putString(KEY_TOKEN, value.trim()).apply()
        }

    var hasConnected: Boolean
        get() = prefs.getBoolean(KEY_CONNECTED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_CONNECTED, value).apply()
        }

    companion object {
        const val DEFAULT_SERVER = "http://127.0.0.1:8787"
        private const val KEY_SERVER = "pocket.server"
        private const val KEY_TOKEN = "pocket.token"
        private const val KEY_CONNECTED = "pocket.connected"
    }
}
