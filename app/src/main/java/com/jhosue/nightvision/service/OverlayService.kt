package com.jhosue.nightvision.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.BrightnessLow
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.jhosue.nightvision.MainActivity
import com.jhosue.nightvision.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class OverlayService : LifecycleService(), SavedStateRegistryOwner {

    companion object {
        const val CHANNEL_ID = "night_shade_service_channel"
        const val NOTIFICATION_ID = 1
        
        const val ACTION_STOP = "com.jhosue.nightvision.ACTION_STOP"
        const val ACTION_ADJUST = "com.jhosue.nightvision.ACTION_ADJUST"
        const val ACTION_SERVICE_STOPPED = "com.jhosue.nightvision.ACTION_SERVICE_STOPPED"
        const val ACTION_UPDATE_SETTINGS = "com.jhosue.nightvision.ACTION_UPDATE_SETTINGS"
        
        // State
        var isRunning = false
    }

    private var windowManager: WindowManager? = null
    
    // Views
    private var dimmerView: ComposeView? = null
    private var widgetView: ComposeView? = null
    private var dimmerParams: WindowManager.LayoutParams? = null

    // State Variables (Observable for Compose)
    private val _opacity = mutableFloatStateOf(0.4f)
    private val _warmth = mutableFloatStateOf(0.5f) // 0.0 (Black) -> 1.0 (Amber)
    private val _isBlueLightEnabled = mutableStateOf(false)
    private val _isWidgetVisible = mutableStateOf(false)
    
    // Auto-Hide Job
    private var autoHideJob: Job? = null

    // SavedStateRegistry Implementation
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    // Broadcast Receiver for Settings Updates
    private val settingsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_UPDATE_SETTINGS) {
                refreshSettings()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        savedStateRegistryController.performRestore(null)
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        
        // Register Settings Receiver
        val filter = IntentFilter(ACTION_UPDATE_SETTINGS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
             registerReceiver(settingsReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
             registerReceiver(settingsReceiver, filter)
        }
        
        refreshSettings()
    }

    private fun refreshSettings() {
        val prefs = getSharedPreferences("night_shade_prefs", Context.MODE_PRIVATE)
        _isBlueLightEnabled.value = prefs.getBoolean("PREF_BLUE_LIGHT", false)
        _warmth.value = prefs.getFloat("PREF_WARMTH", 0.5f)
        
        // Force redraw if needed (Compose handles state changes automatically)
    }

    private fun saveWarmthPref(value: Float) {
        val prefs = getSharedPreferences("night_shade_prefs", Context.MODE_PRIVATE)
        prefs.edit().putFloat("PREF_WARMTH", value).apply()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)

        try {
            android.util.Log.d("NightShade", "onStartCommand called with action: ${intent?.action}")

            if (intent?.action == ACTION_STOP) {
                cleanupViews()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return Service.START_NOT_STICKY
            }
            
            createNotificationChannel()
            val notification = buildNotification()
            startForeground(NOTIFICATION_ID, notification)

            if (dimmerView == null) setupDimmer()
            if (widgetView == null) setupWidget()

            if (intent?.action == ACTION_ADJUST) {
                handleAdjustAction()
            } else if (intent?.action == null) {
                showWidget()
            }

            return Service.START_STICKY
        } catch (e: Exception) {
            e.printStackTrace()
            stopSelf()
            return Service.START_NOT_STICKY
        }
    }

    private fun handleAdjustAction() {
        showWidget()
        try {
            @Suppress("DEPRECATION")
            sendBroadcast(Intent(Intent.ACTION_CLOSE_SYSTEM_DIALOGS))
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }
    
    // --------------------------------------------------------------------------------
    // SETUP: DIMMER (Black/Amber Curtain)
    // --------------------------------------------------------------------------------
    private fun setupDimmer() {
        dimmerView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayService)
            setViewTreeSavedStateRegistryOwner(this@OverlayService)
            setContent {
                // Color Logic
                val baseColor = if (_isBlueLightEnabled.value) {
                    val amber = Color(0xFFFF7D00)
                    val black = Color.Black
                    // Manual Lerp
                    val r = black.red + (amber.red - black.red) * _warmth.value
                    val g = black.green + (amber.green - black.green) * _warmth.value
                    val b = black.blue + (amber.blue - black.blue) * _warmth.value
                    Color(r, g, b)
                } else {
                    Color.Black
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(baseColor.copy(alpha = _opacity.value))
                )
            }
        }
        
        dimmerParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        
        safeAddView(dimmerView, dimmerParams)
    }

    // --------------------------------------------------------------------------------
    // SETUP: WIDGET (Control UI)
    // --------------------------------------------------------------------------------
    private fun setupWidget() {
        widgetView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@OverlayService)
            setViewTreeSavedStateRegistryOwner(this@OverlayService)
            setContent {
                MaterialTheme {
                    if (_isWidgetVisible.value) {
                        OverlayWidgetContent(
                            opacity = _opacity.value,
                            warmth = _warmth.value,
                            isBlueLightEnabled = _isBlueLightEnabled.value,
                            onOpacityChange = { newAlpha ->
                                _opacity.value = newAlpha
                                updateDimmerAlpha(newAlpha)
                                cancelAutoHide() 
                                applyMinimumBrightness() 
                            },
                            onWarmthChange = { newWarmth ->
                                _warmth.value = newWarmth
                                cancelAutoHide()
                            },
                            onWarmthChangeFinished = {
                                saveWarmthPref(_warmth.value)
                                startAutoHide()
                            },
                            onOpacityChangeFinished = {
                                startAutoHide() 
                            },
                            onClose = { hideWidget() },
                            onSettingsClick = { 
                                hideWidget()
                                val intent = Intent(this@OverlayService, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                }
                                startActivity(intent)
                            },
                            onTap = {
                                startAutoHide()
                            }
                        )
                    }
                }
            }
        }

        widgetView?.setOnTouchListener { v, event ->
            if (event.action == MotionEvent.ACTION_OUTSIDE) {
                hideWidget()
                true 
            } else {
                false
            }
        }

        val widgetParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }
        
        safeAddView(widgetView, widgetParams)
    }

    // --------------------------------------------------------------------------------
    // LOGIC & HELPERS
    // --------------------------------------------------------------------------------

    private fun safeAddView(view: View?, params: WindowManager.LayoutParams?) {
        try {
            android.util.Log.d("NightShade", "Adding view to WindowManager...")
            windowManager?.addView(view, params)
            android.util.Log.d("NightShade", "View added successfully")
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun updateDimmerAlpha(alpha: Float) {
        dimmerParams?.let {
            it.alpha = alpha
            try {
                windowManager?.updateViewLayout(dimmerView, it)
            } catch (e: Exception) { e.printStackTrace() }
        }
    }
    
    // Internal State for Brightness Restore
    private var originalBrightnessMode: Int = -1
    private var originalBrightnessLevel: Int = -1
    private var isOriginalStateSaved: Boolean = false

    private fun saveOriginalBrightness() {
        if (isOriginalStateSaved) return 
        try {
            val resolver = contentResolver
            originalBrightnessMode = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, -1)
            originalBrightnessLevel = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, -1)
            isOriginalStateSaved = true
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun restoreOriginalBrightness() {
        if (!isOriginalStateSaved) return
        try {
            val resolver = contentResolver
            if (Settings.System.canWrite(this)) {
                if (originalBrightnessLevel in 0..255) {
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, originalBrightnessLevel)
                }
                if (originalBrightnessMode != -1) {
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, originalBrightnessMode)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun applyMinimumBrightness() {
        val prefs = getSharedPreferences("night_shade_prefs", Context.MODE_PRIVATE)
        val shouldMinimize = prefs.getBoolean("PREF_MIN_BRIGHTNESS", false)
        if (!shouldMinimize) return

        try {
            if (Settings.System.canWrite(applicationContext)) {
                saveOriginalBrightness()
                val resolver = applicationContext.contentResolver
                try {
                    Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                } catch (e: Exception) {}
                Settings.System.putInt(resolver, Settings.System.SCREEN_BRIGHTNESS, 1)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun showWidget() {
        _isWidgetVisible.value = true
        widgetView?.visibility = View.VISIBLE
        startAutoHide() 
        applyMinimumBrightness()
    }

    private fun hideWidget() {
        _isWidgetVisible.value = false
        widgetView?.visibility = View.GONE
        cancelAutoHide()
    }

    private fun startAutoHide() {
        cancelAutoHide()
        autoHideJob = lifecycleScope.launch {
            delay(4000) 
            hideWidget()
        }
    }

    private fun cancelAutoHide() {
        autoHideJob?.cancel()
        autoHideJob = null
    }

    private fun cleanupViews() {
        try {
            if (dimmerView != null) {
                windowManager?.removeView(dimmerView)
                dimmerView = null
            }
            if (widgetView != null) {
                windowManager?.removeView(widgetView)
                widgetView = null
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        try { unregisterReceiver(settingsReceiver) } catch(e: Exception) {}
        sendBroadcast(Intent(ACTION_SERVICE_STOPPED))
        cleanupViews()
        restoreOriginalBrightness() 
    }

    // --------------------------------------------------------------------------------
    // UI: COMPOSE CONTENT
    // --------------------------------------------------------------------------------
    @Composable
    fun OverlayWidgetContent(
        opacity: Float,
        warmth: Float,
        isBlueLightEnabled: Boolean,
        onOpacityChange: (Float) -> Unit,
        onWarmthChange: (Float) -> Unit,
        onWarmthChangeFinished: () -> Unit,
        onOpacityChangeFinished: () -> Unit,
        onClose: () -> Unit,
        onSettingsClick: () -> Unit,
        onTap: () -> Unit
    ) {
        Card(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(0.9f)
                .shadow(elevation = 16.dp, shape = RoundedCornerShape(24.dp), spotColor = Color(0xFF2563EB))
                .clickable(
                    interactionSource = androidx.compose.foundation.interaction.MutableInteractionSource(),
                    indication = null
                ) { onTap() }, 
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF131722))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(32.dp).background(Color(0xFF2563EB), CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Text("🌙", fontSize = 16.sp) }
                    Spacer(Modifier.width(12.dp))
                    Text("Night Shade", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.Gray)
                    }
                }

                // Opacity Control
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text("OPACIDAD", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2563EB), letterSpacing = 1.sp)
                        Text("${(opacity * 100).toInt()}%", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.BrightnessLow, null, tint = Color.Gray, modifier = Modifier.size(20.dp))
                        Slider(
                            value = opacity,
                            onValueChange = onOpacityChange,
                            onValueChangeFinished = onOpacityChangeFinished, 
                            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color(0xFF2563EB), inactiveTrackColor = Color(0xFF333A4D))
                        )
                    }
                }

                // Blue Light Control (Conditional)
                if (isBlueLightEnabled) {
                    HorizontalDivider(color = Color(0xFF252A36), thickness = 1.dp)
                    
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Text("CALIDEZ", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFF7D00), letterSpacing = 1.sp)
                            Text("${(warmth * 100).toInt()}%", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.WbSunny, null, tint = Color(0xFFFF7D00).copy(alpha = 0.7f), modifier = Modifier.size(20.dp))
                            Slider(
                                value = warmth,
                                onValueChange = onWarmthChange,
                                onValueChangeFinished = onWarmthChangeFinished,
                                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White, 
                                    activeTrackColor = Color(0xFFFF7D00), 
                                    inactiveTrackColor = Color(0xFF333A4D)
                                )
                            )
                        }
                    }
                }

                // Settings Button (Bottom Right)
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Default.Settings, "Settings", tint = Color.Gray, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Night Shade Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controls the screen dimmer"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }

    private fun buildNotification(): Notification {
        val adjustIntent = Intent(this, com.jhosue.nightvision.NotificationActionActivity::class.java).apply {
             action = ACTION_ADJUST
             flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val adjustPendingIntent = PendingIntent.getActivity(
            this, 2, adjustIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, com.jhosue.nightvision.NotificationActionActivity::class.java).apply {
             action = ACTION_STOP
             flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val stopPendingIntent = PendingIntent.getActivity(
            this, 1, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val mainActivityIntent = Intent(this, MainActivity::class.java)
        val mainPendingIntent = PendingIntent.getActivity(
            this, 0, mainActivityIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        
        return androidx.core.app.NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Night Shade Running")
            .setContentText("Dimmer Active")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(mainPendingIntent)
            .addAction(android.R.drawable.ic_menu_edit, "Adjust", adjustPendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPendingIntent)
            .setOngoing(true)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_LOW)
            .setForegroundServiceBehavior(androidx.core.app.NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }
}
