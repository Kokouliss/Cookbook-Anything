package com.cookbookanything.app.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.cookbookanything.app.MainActivity
import com.cookbookanything.app.R

/**
 * The step being cooked, kept in the status bar while cooking mode is open, so a cook who leaves to
 * answer a message still sees "Step 3 of 7" and the timer running down. On Android 16 and newer it
 * asks to be a live update (the chip beside the clock); older phones show an ordinary silent
 * notification.
 */
object CookingStatus {
    private const val CHANNEL_ID = "cooking"
    private const val NOTIFICATION_ID = 9_003

    // If the app is killed mid-recipe nothing would take the status away, so it lets go by itself.
    private const val LETS_GO_AFTER_MS = 3 * 60 * 60 * 1000L

    fun createChannel(context: Context) {
        // Low: it must never ring or buzz, it is only there to be glanced at.
        val channel = NotificationChannel(CHANNEL_ID, context.getString(R.string.cooking_channel), NotificationManager.IMPORTANCE_LOW)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun show(context: Context, recipeTitle: String, step: Int, steps: Int, stepText: String, timerEndsAt: Long?) {
        if (!ReminderWorker.canNotify(context)) return
        val position = context.getString(R.string.step_of, step, steps)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(if (timerEndsAt != null) R.drawable.ic_timer else R.drawable.ic_cookbook)
            .setContentTitle("$position · $recipeTitle")
            .setContentText(stepText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(stepText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setRequestPromotedOngoing(true)
            .setTimeoutAfter(LETS_GO_AFTER_MS)
            // No extras: the tap only brings the app forward, and cooking mode is still on top there.
            .setContentIntent(ReminderWorker.openApp(context, NOTIFICATION_ID, Intent(context, MainActivity::class.java)))
        if (timerEndsAt != null) {
            // The system counts down by itself, so nothing has to wake up each second.
            notification.setWhen(timerEndsAt).setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
        } else {
            notification.setShowWhen(false).setShortCriticalText("$step/$steps")
        }
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification.build())
    }

    fun clear(context: Context) = NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID)
}
