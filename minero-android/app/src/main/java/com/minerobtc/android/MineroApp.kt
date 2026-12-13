package com.minerobtc.android

import android.app.Application
import android.util.Log
import com.minerobtc.android.core.LogLevel
import com.minerobtc.android.core.MinerLog
import com.minerobtc.android.service.MinerController
import com.minerobtc.android.service.Notifications

class MineroApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MinerLog.sink = { level, tag, message, error ->
            val fullTag = "MineroBTC/$tag"
            when (level) {
                LogLevel.DEBUG -> Log.d(fullTag, message, error)
                LogLevel.INFO -> Log.i(fullTag, message, error)
                LogLevel.WARN -> Log.w(fullTag, message, error)
                LogLevel.ERROR -> Log.e(fullTag, message, error)
            }
        }
        Notifications.createChannel(this)
        MinerController.init(this)
    }
}
