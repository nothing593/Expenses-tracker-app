package com.moneytracker.app

import android.app.Application
import androidx.work.Configuration
import com.moneytracker.app.data.AppDatabase
import com.moneytracker.app.data.Repository
import com.moneytracker.app.data.SettingsRepository
import com.moneytracker.app.reminders.Reminders

class AppContainer(app: Application) {
    val database = AppDatabase.create(app)
    val repository = Repository(database)
    val settings = SettingsRepository(app)
}

class MoneyTrackerApp : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Reminders.createChannel(this)
        if (BuildConfig.AUTO_DETECT) com.moneytracker.app.sms.PaymentDetector.createChannel(this)
        Reminders.schedule(this)
    }
}
