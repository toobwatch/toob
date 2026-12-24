package watch.toob.tv.redesign.phone.news

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import watch.toob.common.app.models.local.LocalSubscriptions
import watch.toob.common.misc.DeviceKind
import watch.toob.tv.redesign.youtube.BackendInit
import java.util.concurrent.TimeUnit

internal class NewsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val context = applicationContext
        withContext(Dispatchers.Main) { BackendInit.ensure(context) }
        if (!isWanted(context)) {
            cancel(context)
            return Result.success()
        }
        return when (val check = ChannelBells.check(context)) {
            is NewsCheck.Done -> {
                NewsNotifier.show(context, check.fresh)
                Result.success()
            }
            NewsCheck.Failed -> if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
        }
    }

    companion object {
        private const val NAME = "toob_channel_news"
        private const val HOURS = 6L
        private const val RETRY_MINUTES = 20L
        private const val MAX_RETRIES = 3

        fun refresh(context: Context) {
            ChannelBells.prune(context)
            if (!isWanted(context)) return cancel(context)
            val request = PeriodicWorkRequest.Builder(NewsWorker::class.java, HOURS, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, RETRY_MINUTES, TimeUnit.MINUTES)
                .setInitialDelay(HOURS, TimeUnit.HOURS)
                .build()
            runCatching { WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request) }
        }

        private fun isWanted(context: Context) = DeviceKind.isTouch(context) && LocalSubscriptions.withBell().isNotEmpty()

        private fun cancel(context: Context) {
            runCatching { WorkManager.getInstance(context).cancelUniqueWork(NAME) }
            NewsNotifier.cancelAll(context)
        }
    }
}
