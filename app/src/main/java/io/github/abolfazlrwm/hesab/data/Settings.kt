package io.github.abolfazlrwm.hesab.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small app preferences (no financial data here). */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("hesab", Context.MODE_PRIVATE)
    private val onboarded = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDED, false))

    val isOnboarded: StateFlow<Boolean> = onboarded.asStateFlow()

    fun setOnboarded(value: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDED, value).apply()
        onboarded.value = value
    }

    var lastInboxImport: Long
        get() = prefs.getLong(KEY_LAST_IMPORT, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_IMPORT, value).apply()

    internal var checkedOverdrafts: Boolean
        get() = prefs.getBoolean(KEY_OVERDRAFTS_CHECKED, false)
        set(value) = prefs.edit().putBoolean(KEY_OVERDRAFTS_CHECKED, value).apply()

    private companion object {
        const val KEY_ONBOARDED = "onboarded"
        const val KEY_LAST_IMPORT = "last_inbox_import"
        const val KEY_OVERDRAFTS_CHECKED = "overdrafts_checked"
    }
}
