package com.example

import android.app.Application
import com.example.service.OrderNotificationWorker
import com.example.util.NotificationHelper

class SawitNiagaApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)
        OrderNotificationWorker.schedule(this)
    }
}
