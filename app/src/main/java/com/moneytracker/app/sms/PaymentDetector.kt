package com.moneytracker.app.sms

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.moneytracker.app.MainActivity
import com.moneytracker.app.MoneyTrackerApp
import com.moneytracker.app.R
import com.moneytracker.app.data.PendingPayment
import com.moneytracker.app.data.TransactionType
import com.moneytracker.app.util.Money
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Turns bank SMS into "add this?" prompts. Everything happens on the phone:
 * the app has no internet permission, and the SMS text is never saved.
 */
object PaymentDetector {
    const val CHANNEL_ID = "detected_payments"
    private const val NOTIFICATION_BASE = 20_000

    fun hasSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED

    fun hasReadPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Detected payments", NotificationManager.IMPORTANCE_HIGH)
            .apply { description = "Payments found in bank SMS, waiting for you to add them" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Handles one incoming SMS. Returns the stored pending id, or null if it wasn't a new payment. */
    suspend fun handle(context: Context, sender: String?, body: String, receivedAt: Long, notify: Boolean): Long? {
        val parsed = BankSmsParser.parse(sender, body) ?: return null
        val repo = (context.applicationContext as MoneyTrackerApp).container.repository
        val id = repo.addDetected(
            PendingPayment(
                fingerprint = parsed.fingerprint,
                type = parsed.type,
                amountMinor = parsed.amountMinor,
                merchant = parsed.merchant,
                account = parsed.account,
                method = parsed.method,
                category = parsed.category,
                receivedAt = receivedAt,
            )
        ) ?: return null
        if (notify) {
            val currency = (context.applicationContext as MoneyTrackerApp).container.settings.settings.first().currencyCode
            repo.pendingPayment(id)?.let { showPrompt(context, it, currency) }
        }
        return id
    }

    /** One-time scan of the inbox. Results wait in the review list; no notifications. */
    suspend fun importPast(context: Context, days: Int = 90): Int = withContext(Dispatchers.IO) {
        if (!hasReadPermission(context)) return@withContext 0
        val cutoff = System.currentTimeMillis() - days * 24L * 60 * 60 * 1000
        var found = 0
        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            "${Telephony.Sms.DATE} > ?",
            arrayOf(cutoff.toString()),
            "${Telephony.Sms.DATE} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                val sender = c.getString(0)
                if (!BankSmsParser.isBankSender(sender)) continue
                if (handle(context, sender, c.getString(1) ?: continue, c.getLong(2), notify = false) != null) found++
            }
        }
        found
    }

    fun showPrompt(context: Context, p: PendingPayment, currency: String) {
        if (!com.moneytracker.app.reminders.Reminders.canNotify(context)) return
        val amount = Money.format(p.amountMinor, currency)
        val title = if (p.type == TransactionType.EXPENSE) "$amount to ${p.merchant}" else "$amount from ${p.merchant}"
        val detail = buildString {
            append(p.category.label)
            p.account?.let { append(" · ••").append(it) }
            append(" · Add it?")
        }
        val open = PendingIntent.getActivity(
            context, p.id.toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_REVIEW, true)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(detail)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, "Add", actionIntent(context, p.id, PaymentActionReceiver.ACTION_ADD))
            .addAction(0, "Ignore", actionIntent(context, p.id, PaymentActionReceiver.ACTION_IGNORE))
            .build()
        try {
            NotificationManagerCompat.from(context).notify(notificationId(p.id), notification)
        } catch (e: SecurityException) {
            // Notification permission was revoked; the payment still waits in the review list.
        }
    }

    fun cancelPrompt(context: Context, id: Long) = NotificationManagerCompat.from(context).cancel(notificationId(id))

    private fun notificationId(id: Long) = NOTIFICATION_BASE + (id % 100_000).toInt()

    private fun actionIntent(context: Context, id: Long, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, (id * 2 + if (action == PaymentActionReceiver.ACTION_ADD) 0 else 1).toInt(),
            Intent(context, PaymentActionReceiver::class.java).setAction(action).putExtra(PaymentActionReceiver.EXTRA_ID, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
}

/** Receives new SMS from the system. Only the system can send this broadcast (BROADCAST_SMS). */
class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val result = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val settings = (context.applicationContext as MoneyTrackerApp).container.settings.settings.first()
                if (!settings.smsDetection) return@launch
                // Long SMS arrive in parts; join them per sender.
                messages.groupBy { it.originatingAddress }.forEach { (sender, parts) ->
                    val body = parts.joinToString("") { it.messageBody.orEmpty() }
                    PaymentDetector.handle(context, sender, body, parts.first().timestampMillis, notify = true)
                }
            } finally {
                result.finish()
            }
        }
    }
}

/** Handles the Add / Ignore buttons on the notification. Not exported: only this app can trigger it. */
class PaymentActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(EXTRA_ID, -1).takeIf { it > 0 } ?: return
        val repo = (context.applicationContext as MoneyTrackerApp).container.repository
        val result = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_ADD -> repo.confirmDetected(id)
                    ACTION_IGNORE -> repo.ignoreDetected(id)
                }
                PaymentDetector.cancelPrompt(context, id)
            } finally {
                result.finish()
            }
        }
    }

    companion object {
        const val ACTION_ADD = "com.moneytracker.app.ADD_DETECTED"
        const val ACTION_IGNORE = "com.moneytracker.app.IGNORE_DETECTED"
        const val EXTRA_ID = "pending_id"
    }
}
