package io.github.abolfazlrwm.hesab

import android.app.Application
import android.content.Context
import io.github.abolfazlrwm.hesab.data.HesabDatabase
import io.github.abolfazlrwm.hesab.data.Settings
import io.github.abolfazlrwm.hesab.data.TransactionRepository

/** Manual dependency container: small app, no DI framework needed. */
class AppContainer(context: Context, database: HesabDatabase = HesabDatabase.create(context)) {
    val settings = Settings(context)
    val repository = TransactionRepository(database, BuildConfig.VERSION_NAME)
}

class HesabApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
