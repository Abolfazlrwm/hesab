package io.github.abolfazlrwm.hesab.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Small app preferences (no financial data here). */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("hesab", Context.MODE_PRIVATE)
    private val onboarded = MutableStateFlow(prefs.getBoolean(KEY_ONBOARDED, false))
    private val lockEnabled = MutableStateFlow(prefs.getBoolean(KEY_LOCK_ENABLED, false))
    private val amountsHidden = MutableStateFlow(prefs.getBoolean(KEY_AMOUNTS_HIDDEN, false))

    val isOnboarded: StateFlow<Boolean> = onboarded.asStateFlow()
    val isLockEnabled: StateFlow<Boolean> = lockEnabled.asStateFlow()
    val areAmountsHidden: StateFlow<Boolean> = amountsHidden.asStateFlow()

    fun setOnboarded(value: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDED, value).apply()
        onboarded.value = value
    }

    fun setLockEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_LOCK_ENABLED, value).apply()
        lockEnabled.value = value
    }

    fun setAmountsHidden(value: Boolean) {
        prefs.edit().putBoolean(KEY_AMOUNTS_HIDDEN, value).apply()
        amountsHidden.value = value
    }

    internal var checkedOverdrafts: Boolean
        get() = prefs.getBoolean(KEY_OVERDRAFTS_CHECKED, false)
        set(value) = prefs.edit().putBoolean(KEY_OVERDRAFTS_CHECKED, value).apply()

    internal var matchedOwnTransfers: Boolean
        get() = prefs.getBoolean(KEY_OWN_TRANSFERS_MATCHED, false)
        set(value) = prefs.edit().putBoolean(KEY_OWN_TRANSFERS_MATCHED, value).apply()

    private companion object {
        const val KEY_ONBOARDED = "onboarded"
        const val KEY_LOCK_ENABLED = "lock_enabled"
        const val KEY_AMOUNTS_HIDDEN = "amounts_hidden"
        const val KEY_OVERDRAFTS_CHECKED = "overdrafts_checked"
        const val KEY_OWN_TRANSFERS_MATCHED = "own_transfers_matched"
    }
}
