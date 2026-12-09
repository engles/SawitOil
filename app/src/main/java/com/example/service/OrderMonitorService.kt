package com.example.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.data.local.ServerPreferences
import com.example.data.remote.SawitApiService
import com.example.util.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class OrderMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        val notification = NotificationHelper.buildBackgroundMonitorNotification(this)
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NotificationHelper.MONITOR_NOTIFICATION_ID,
            notification,
            fgType
        )

        startPollingLoop()
        return START_STICKY
    }

    private fun startPollingLoop() {
        if (pollingJob?.isActive == true) return
        pollingJob = serviceScope.launch {
            val prefs = ServerPreferences(applicationContext)
            val api = SawitApiService(prefs.baseUrlFlow.first())

            while (isActive) {
                try {
                    val enabled = prefs.isRealtimeMonitorEnabledFlow.first()
                    if (!enabled) {
                        stopSelf()
                        break
                    }
                    val currentUrl = prefs.baseUrlFlow.first()
                    if (api.baseUrl != currentUrl) {
                        api.updateBaseUrl(currentUrl)
                    }
                    val lastNotifiedId = prefs.lastNotifiedIdFlow.first()
                    val readIds = prefs.readNotificationIdsFlow.first()
                    val list = api.fetchNotifications()
                    if (list.isNotEmpty()) {
                        val maxId = list.maxOf { it.id }
                        if (lastNotifiedId > 0) {
                            list.filter { it.id > lastNotifiedId && !it.isRead && !readIds.contains(it.id) }
                                .forEach { n ->
                                    NotificationHelper.showOrderAlert(
                                        context = applicationContext,
                                        id = n.id,
                                        title = n.title,
                                        body = n.message
                                    )
                                }
                        }
                        prefs.saveLastNotifiedId(maxId)
                    }
                } catch (_: Exception) {
                    // Abaikan gangguan jaringan sementara di latar belakang
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15+ dataSync FGS timeout compliance; WorkManager continues periodic checks.
        stopSelf()
    }

    override fun onDestroy() {
        pollingJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val POLL_INTERVAL_MS = 12_000L
        private const val ACTION_STOP = "com.example.service.ACTION_STOP_ORDER_MONITOR"

        fun start(context: Context) {
            if (!NotificationHelper.hasNotificationPermission(context)) return
            runCatching {
                val intent = Intent(context, OrderMonitorService::class.java)
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, OrderMonitorService::class.java))
            }
        }
    }
}
