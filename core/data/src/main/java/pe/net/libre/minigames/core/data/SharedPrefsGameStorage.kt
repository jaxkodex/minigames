package pe.net.libre.minigames.core.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** [GameStorage] backed by one SharedPreferences file per game, named `game.<gameId>`. */
class SharedPrefsGameStorage(private val prefs: SharedPreferences) : GameStorage {

    constructor(context: Context, gameId: String) : this(
        context.applicationContext.getSharedPreferences("game.$gameId", Context.MODE_PRIVATE)
    )

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String?) = prefs.edit {
        if (value == null) remove(key) else putString(key, value)
    }

    override fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)

    override fun putInt(key: String, value: Int) = prefs.edit { putInt(key, value) }
}
