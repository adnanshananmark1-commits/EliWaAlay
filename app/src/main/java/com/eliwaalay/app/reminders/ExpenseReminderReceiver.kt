package com.eliwaalay.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ExpenseReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (ExpenseReminderScheduler.shouldSendNow(context)) {
            ExpenseReminderScheduler.showNotification(context)
        }
        ExpenseReminderScheduler.schedule(context, forceNextDay = true)
    }
}
