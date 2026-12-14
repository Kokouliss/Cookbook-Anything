package com.cookbookanything.app.reminders

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.cookbookanything.core.domain.cooking.PrepAhead
import com.cookbookanything.core.domain.cooking.prepAhead
import com.cookbookanything.core.domain.cooking.prepReminderAt
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

// shortcut: WorkManager survives reboots with no extra code but can fire some minutes late while the
// phone dozes, move to exact alarms if reminders must be on the minute
@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /**
     * "Time to cook" at [at]. When the recipe's [lines] (ingredients and steps) ask for a head start,
     * such as soaking overnight, a second reminder comes when that is due.
     */
    fun schedule(scheduleId: String, recipeId: String, recipeTitle: String, coverPhoto: String?, at: Long, lines: List<String>) {
        enqueue(scheduleId, at, recipeId, recipeTitle, coverPhoto, prep = null)
        prepAhead(lines)?.let { prep ->
            enqueue(scheduleId + PREP_SUFFIX, prepReminderAt(at, prep, ZoneId.systemDefault()), recipeId, recipeTitle, coverPhoto, prep)
        }
    }

    private fun enqueue(workName: String, at: Long, recipeId: String, recipeTitle: String, coverPhoto: String?, prep: PrepAhead?) {
        val delay = at - System.currentTimeMillis()
        if (delay <= 0) return
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    ReminderWorker.KEY_RECIPE_ID to recipeId,
                    ReminderWorker.KEY_RECIPE_TITLE to recipeTitle,
                    ReminderWorker.KEY_COVER_PHOTO to coverPhoto,
                    ReminderWorker.KEY_PREP_LINE to prep?.line,
                    ReminderWorker.KEY_PREP_EVENING to (prep != null && prep.hoursBefore == null),
                ),
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(workName, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancel(scheduleId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(scheduleId)
        WorkManager.getInstance(context).cancelUniqueWork(scheduleId + PREP_SUFFIX)
    }

    private companion object {
        const val PREP_SUFFIX = "-prep"
    }
}
