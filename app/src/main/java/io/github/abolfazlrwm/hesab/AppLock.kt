package io.github.abolfazlrwm.hesab

import android.os.SystemClock
import io.github.abolfazlrwm.hesab.data.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val MINUTE = 60_000L

/** Closes the ledger when the app starts and after a minute away. The phone's own screen lock opens it. */
class AppLock(
    private val settings: Settings,
    private val isPhoneSecure: () -> Boolean,
    private val clock: () -> Long = SystemClock::elapsedRealtime,
) {
    private val locked = MutableStateFlow(settings.isLockEnabled.value)
    private var leftAt = clock()

    val isLocked: StateFlow<Boolean> = locked.asStateFlow()

    fun onLeave() {
        leftAt = clock()
    }

    fun onReturn() {
        val expired = locked.value || clock() - leftAt >= MINUTE
        // If the phone has no screen lock any more, nothing could open the ledger again.
        locked.value = expired && settings.isLockEnabled.value && isPhoneSecure()
    }

    fun unlock() {
        locked.value = false
    }

    /** The phone's owner has just been confirmed, so the ledger stays open. */
    fun setEnabled(enabled: Boolean) {
        settings.setLockEnabled(enabled)
        unlock()
    }
}
