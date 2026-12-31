package io.github.abolfazlrwm.hesab

import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import io.github.abolfazlrwm.hesab.data.HesabDatabase
import io.github.abolfazlrwm.hesab.data.Settings
import io.github.abolfazlrwm.hesab.data.TransactionRepository

class AppContainer(context: Context, database: HesabDatabase = HesabDatabase.create(context)) {
    val settings = Settings(context)
    val lock = AppLock(settings, isPhoneSecure = { context.getSystemService(KeyguardManager::class.java).isDeviceSecure })
    val repository = TransactionRepository(database, BuildConfig.VERSION_NAME)

    internal suspend fun recheckOverdraftsOnce() {
        if (settings.checkedOverdrafts) return
        repository.recheckStoredBalances()
        settings.checkedOverdrafts = true
    }

    internal suspend fun matchOwnTransfersOnce() {
        if (settings.matchedOwnTransfers) return
        repository.matchStoredTransfers()
        settings.matchedOwnTransfers = true
    }
}

class HesabApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
