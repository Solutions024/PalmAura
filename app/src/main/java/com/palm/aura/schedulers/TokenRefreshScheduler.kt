package com.palm.aura.schedulers

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.work.*
import com.palm.aura.workers.TokenRefreshWorker
import java.util.concurrent.TimeUnit

object TokenRefreshScheduler {
    private const val TAG = "TokenRefreshScheduler"
    private const val WORK_NAME = "TokenRefreshWork"
    private const val BUFFER_SECONDS = 60L // Refresh 1 min before expiry
    private const val MIN_DELAY_SECONDS = 60L // At least 1 min delay

    /**
     * Schedule a one-time token refresh based on the token's expiry timestamp.
     * @param context Android context
     * @param accessTokenExpiresAt Epoch time in seconds when token expires
     */
    fun schedule(context: Context, accessTokenExpiresAt: Long) {
        val currentTimeSec = System.currentTimeMillis() / 1000
        val delaySeconds = (accessTokenExpiresAt - BUFFER_SECONDS) - currentTimeSec
        val delay = delaySeconds.coerceAtLeast(MIN_DELAY_SECONDS)

        Log.d(TAG, "Scheduling one-time token refresh. Delay: $delay seconds")

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<TokenRefreshWorker>()
            .setInitialDelay(delay, TimeUnit.SECONDS)
            .setConstraints(constraints)
            .addTag(WORK_NAME)
            .build()

        val workManager = WorkManager.getInstance(context)
        workManager.enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request
        )

        observeWorkState(workManager)
    }

    /**
     * Immediately trigger a token refresh (e.g., on login or forced refresh).
     */
    fun triggerImmediately(context: Context) {
        Log.d(TAG, "Triggering immediate token refresh")

        val request = OneTimeWorkRequestBuilder<TokenRefreshWorker>()
            .addTag("$WORK_NAME-Immediate")
            .build()

        val workManager = WorkManager.getInstance(context)
        workManager.enqueueUniqueWork(
            "$WORK_NAME-Immediate",
            ExistingWorkPolicy.REPLACE,
            request
        )

        observeWorkState(workManager, "$WORK_NAME-Immediate")
    }

    /**
     * Cancel any scheduled token refresh jobs.
     */
    fun cancel(context: Context) {
        Log.d(TAG, "Cancelling token refresh work")
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(WORK_NAME)
    }

    /**
     * Observe and log work state.
     */
    private fun observeWorkState(workManager: WorkManager, name: String = WORK_NAME) {
        Handler(Looper.getMainLooper()).post {
            workManager.getWorkInfosForUniqueWorkLiveData(name)
                .observeForever { workInfos ->
                    workInfos?.forEach { info ->
                        Log.d(TAG, "Work info: ID=${info.id}, State=${info.state}, Tags=${info.tags}")
                    }
                }
        }
    }
}
