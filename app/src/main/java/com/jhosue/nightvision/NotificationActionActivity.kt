package com.jhosue.nightvision

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import com.jhosue.nightvision.service.OverlayService

/**
 * Trampoline Activity to force-close the Notification Shade
 * and show the widget without bringing the main app to front.
 */
class NotificationActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Forward the action (ADJUST or STOP) to the Service
        val targetAction = intent.action ?: OverlayService.ACTION_ADJUST
        
        val serviceIntent = Intent(this, OverlayService::class.java).apply {
            action = targetAction
        }
        
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        
        // Close immediately
        finish()
    }
}
