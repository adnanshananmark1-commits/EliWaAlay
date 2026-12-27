package com.eliwaalay.app.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.eliwaalay.app.MainActivity
import com.eliwaalay.app.R
import com.eliwaalay.app.data.DataStore
import java.util.Calendar

object ExpenseReminderScheduler {
    const val CHANNEL_ID = "eliwaalay_daily_checkin"
    const val EXTRA_OPEN_ADD_EXPENSE = "open_add_expense"
    private const val REQ_CODE = 4401

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notif_channel_desc)
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun schedule(context: Context, forceNextDay: Boolean = false) {
        val store = DataStore(context)
        if (!store.reminderEnabled) {
            cancel(context)
            return
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ExpenseReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, store.reminderHour)
            set(Calendar.MINUTE, store.reminderMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (forceNextDay || timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }

    fun cancel(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ExpenseReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            REQ_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    /**
     * Returns true only when reminders are enabled AND no expense was logged
     * within the 2 hours leading up to the reminder time.
     */
    fun shouldSendNow(context: Context): Boolean {
        val store = DataStore(context)
        if (!store.reminderEnabled) return false
        val now = System.currentTimeMillis()
        val twoHoursMs = 2L * 60L * 60L * 1000L
        val hasRecentExpense = store.getExpenses().any { exp ->
            exp.timestamp in (now - twoHoursMs)..now
        }
        return !hasRecentExpense
    }

    fun showNotification(context: Context) {
        createChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_ADD_EXPENSE, true)
        }
        val contentPi = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val body = pickRandomReminderBody(context)
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_dinar)
            .setColor(0xFF009562.toInt())
            .setContentTitle(context.getString(R.string.notif_title))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentPi)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(REQ_CODE, notif)
    }

    private fun pickRandomReminderBody(context: Context): String {
        val locales = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
        val lang = if (!locales.isEmpty) locales.get(0)?.language else java.util.Locale.getDefault().language
        val isAr = (lang ?: "ar").startsWith("ar")
        val pool = if (isAr) REMINDER_MESSAGES_AR else REMINDER_MESSAGES_EN

        val prefs = context.getSharedPreferences("eliwaalay_store", Context.MODE_PRIVATE)
        val lastIdx = prefs.getInt("last_notif_idx", -1)
        val candidates = pool.indices.filter { it != lastIdx }
        val chosenIdx = candidates.random()
        prefs.edit().putInt("last_notif_idx", chosenIdx).apply()
        return pool[chosenIdx]
    }

    private val REMINDER_MESSAGES_AR = listOf(
        "شو دفعت اليوم؟ خبرني قبل ما تنسى",
        "وين طاروا المصاري اليوم؟ سجّلهم بـ Dinar",
        "المحفظة بتسلّم عليك وبتسألك شو صرفت اليوم",
        "دقيقة وحدة بتنقذك من صدمة آخر الشهر… شو دفعت اليوم؟",
        "قبل ما تسكّر يومك: قهوة؟ مواصلات؟ شو طلع معك اليوم؟",
        "يسعد مساك، لا تنسى تسجّل مصاريف اليوم",
        "خلّي حساباتك مرتّبة، شو دفعت اليوم؟",
        "خطوة صغيرة اليوم بتريّحك آخر الشهر — سجّل مصروفك",
        "صار وقت نحدّث ميزانية اليوم على Dinar",
        "تذكير لطيف: سجّل مصاريفك قبل ما يضيع الرقم",
        "اللي ما بيتسجّل… بيختفي! شو صرفت اليوم؟",
        "خلينا نراقب الراتب سوا قبل ما يزعل منّا",
        "شو صار بالحد اليومي؟ فوت وشوف أديش بقي معك",
        "بتعرف إنك صرت أقرب للادّخار بس لأنك بتسجّل يومياً؟",
        "حساب اليوم على Dinar بياخد أقل من 10 ثوانٍ"
    )

    private val REMINDER_MESSAGES_EN = listOf(
        "What did you spend today? Log it before you forget",
        "Where did today's cash go? Record it in Dinar",
        "Your wallet says hi — what did you spend today?",
        "One minute saves you from end-of-month surprises!",
        "Before wrapping up: coffee, transit, anything else today?",
        "Good evening! Don't forget to log today's expenses",
        "Keep your numbers neat — what did you spend today?",
        "Small step today, stress-free end of month",
        "Time to update today's budget in Dinar",
        "Friendly reminder: log today's spending before it slips away",
        "What doesn't get tracked disappears — log it now!",
        "Let's keep an eye on the salary before it gets mad",
        "How's your daily limit looking? Tap to check",
        "Logging daily puts you one step closer to saving",
        "Updating today in Dinar takes less than 10 seconds"
    )
}
