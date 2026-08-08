package com.example

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView

class AppCleanupService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        try {
            // When app is swiped away from Recent Apps list:
            // 1. Clear cookies
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()

            // 2. Clear WebStorage
            WebStorage.getInstance().deleteAllData()

            // 3. Clear WebView Cache
            val tempWebView = WebView(applicationContext)
            tempWebView.clearCache(true)
            tempWebView.destroy()

            // 4. Mark clean_exit as false so next cold start enforces auto-clean
            val prefs = getSharedPreferences("browser_settings", MODE_PRIVATE)
            prefs.edit().putBoolean("clean_exit", false).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
        stopSelf()
    }
}
