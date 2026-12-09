package com.example.service

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.local.ServerPreferences
import com.example.data.remote.SawitApiService
import com.example.util.NotificationHelper
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class OrderNotificationWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val prefs = ServerPreferences(applicationContext)
            val baseUrl = prefs.baseUrlFlow.first()
            val lastNotifiedId = prefs.lastNotifiedIdFlow.first()
            val readIds = prefs.readNotificationIdsFlow.first()

            val api = SawitApiService(baseUrl)
            val notifications = api.fetchNotifications()
            if (notifications.isNotEmpty()) {
                val maxId = notifications.maxOf { it.id }
                val unread = notifications.filter { !it.isRead && !readIds.contains(it.id) }
                val toAlert = if (lastNotifiedId > 0) {
                    unread.filter { it.id > lastNotifiedId }
                } else {
                    unread.take(3)
                }

                toAlert.forEach { n ->
                    NotificationHelper.showOrderAlert(
                        context = applicationContext,
                        id = n.id,
                        title = n.title,
                        body = n.message
                    )
                }
                prefs.saveLastNotifiedId(maxId)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "sawitniaga_periodic_order_notifications"
        private const val IMMEDIATE_WORK_NAME = "sawitniaga_immediate_order_notifications"

        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<OrderNotificationWorker>(
                15,
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }

        fun enqueueImmediateCheck(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = OneTimeWorkRequestBuilder<OrderNotificationWorker>()
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
