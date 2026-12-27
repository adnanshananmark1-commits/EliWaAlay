package com.eliwaalay.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.eliwaalay.app.data.DataStore
import com.eliwaalay.app.reminders.ExpenseReminderScheduler

class EliWaAlayApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val store = DataStore(this)
        applyTheme(store.themeMode)
        ExpenseReminderScheduler.createChannel(this)
        ExpenseReminderScheduler.schedule(this)
        com.eliwaalay.app.data.ExchangeRateFetcher.refreshIfDue(this)
        runCatching {
            com.google.firebase.analytics.FirebaseAnalytics.getInstance(this)
        }
    }

    companion object {
        fun applyTheme(mode: String) {
            val nightMode = when (mode) {
                DataStore.THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                DataStore.THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
            AppCompatDelegate.setDefaultNightMode(nightMode)
        }
    }
}
