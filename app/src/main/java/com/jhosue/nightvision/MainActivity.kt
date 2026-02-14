package com.jhosue.nightvision

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhosue.nightvision.ui.theme.NightScreenTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // FIX 3: Trampoline Logic - Close Notification Shade & Show Widget
        if (intent.getBooleanExtra("EXTRA_FROM_NOTIFICATION", false)) {
            val serviceIntent = Intent(this, com.jhosue.nightvision.service.OverlayService::class.java).apply {
                action = com.jhosue.nightvision.service.OverlayService.ACTION_ADJUST
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
            moveTaskToBack(true) // Minimize App -> Shows Widget
        }

        enableEdgeToEdge()
        setContent {
            NightScreenTheme {
                MainScreen()
            }
        }
    }
}

@Composable
fun MainScreen() {
    val context = LocalContext.current
    val activity = context as? ComponentActivity

    // Estado: ¿Tiene permiso de overlay?
    var hasOverlayPermission by remember {
        mutableStateOf(Settings.canDrawOverlays(context))
    }

    // Estado: ¿Tiene permiso de notificaciones?
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                androidx.core.content.ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    // Estado: ¿Está corriendo el servicio?
    var isServiceRunning by remember { mutableStateOf(com.jhosue.nightvision.service.OverlayService.isRunning) }

    // Sincronizar estado al Reanudar (OnResume) y escuchar Broadcast de parada
    DisposableEffect(Unit) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(context: android.content.Context?, intent: android.content.Intent?) {
                isServiceRunning = false
            }
        }
        val filter = android.content.IntentFilter(com.jhosue.nightvision.service.OverlayService.ACTION_SERVICE_STOPPED)
        
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
             context.registerReceiver(receiver, filter, android.content.Context.RECEIVER_NOT_EXPORTED)
        } else {
             context.registerReceiver(receiver, filter)
        }
        
        onDispose {
            try { context.unregisterReceiver(receiver) } catch (e: Exception) {}
        }
    }
    
    // Configuración: Preferencias y Estado UI
    val prefs = remember { context.getSharedPreferences("night_shade_prefs", android.content.Context.MODE_PRIVATE) }
    var minBrightnessEnabled by remember { 
        mutableStateOf(prefs.getBoolean("PREF_MIN_BRIGHTNESS", false)) 
    }
    var blueLightEnabled by remember { mutableStateOf(prefs.getBoolean("PREF_BLUE_LIGHT", false)) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    val requestPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { hasOverlayPermission = Settings.canDrawOverlays(context) }

    // Write Settings Permission Launcher
    val writeSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.System.canWrite(context)) {
            minBrightnessEnabled = true
            prefs.edit().putBoolean("PREF_MIN_BRIGHTNESS", true).apply()
        }
    }

    // Check on Resume
    val lifecycleOwner = LocalContext.current as? androidx.lifecycle.LifecycleOwner
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                 isServiceRunning = com.jhosue.nightvision.service.OverlayService.isRunning
                 hasOverlayPermission = Settings.canDrawOverlays(context)
                 // Check if write settings was granted externally
                 if (minBrightnessEnabled && !Settings.System.canWrite(context)) {
                     minBrightnessEnabled = false // Reset if revoked
                     prefs.edit().putBoolean("PREF_MIN_BRIGHTNESS", false).apply()
                 }
            }
        }
        lifecycleOwner?.lifecycle?.addObserver(observer)
        onDispose {
            lifecycleOwner?.lifecycle?.removeObserver(observer)
        }
    }

    // Estado para Double Tap to Exit
    var backPressedTime by remember { mutableLongStateOf(0L) }

    androidx.activity.compose.BackHandler {
        val currentTime = System.currentTimeMillis()
        if (currentTime - backPressedTime < 2000) {
            activity?.finish()
        } else {
            backPressedTime = currentTime
            android.widget.Toast.makeText(context, "Press back again to exit", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val overlayPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { hasOverlayPermission = Settings.canDrawOverlays(context) } // Duplicate logical fix

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted -> hasNotificationPermission = isGranted }

    // Fondo CyberpunkDark
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0E17),
                        Color(0xFF1A1F2E)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(32.dp, Alignment.CenterVertically)
        ) {
            // App Title
            Text(
                text = "Night Shade",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(bottom = 40.dp)
            )

            if (hasOverlayPermission && hasNotificationPermission) {
                // ✅ Todos los Permisos Concedidos
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(24.dp)
                ) {
                    if (!isServiceRunning) {
                        StartButton(
                            onClick = {
                                val serviceIntent = Intent(context, com.jhosue.nightvision.service.OverlayService::class.java)
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                    context.startForegroundService(serviceIntent)
                                } else {
                                    context.startService(serviceIntent)
                                }
                                isServiceRunning = true
                                activity?.moveTaskToBack(true)
                            }
                        )
                    } else {
                        Button(
                            onClick = {
                                val stopIntent = Intent(context, com.jhosue.nightvision.service.OverlayService::class.java).apply {
                                    action = com.jhosue.nightvision.service.OverlayService.ACTION_STOP
                                }
                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                                    context.startForegroundService(stopIntent)
                                } else {
                                    context.startService(stopIntent)
                                }
                                isServiceRunning = false 
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFEF4444), // Red
                                contentColor = Color.White
                            ),
                            modifier = Modifier.widthIn(min = 200.dp).height(56.dp)
                        ) {
                            Text("STOP SERVICE", fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                    }
                }
            } else {
                // ❌ Faltan Permisos
                PermissionCard(
                    missingOverlay = !hasOverlayPermission,
                    missingNotification = !hasNotificationPermission,
                    onGrantClick = {
                        if (!hasOverlayPermission) {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            overlayPermissionLauncher.launch(intent)
                        } else if (!hasNotificationPermission) {
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    }
                )
            }
        }
        
        // ⚙️ Settings Icon (Top Right)
        IconButton(
            onClick = { showSettingsDialog = true },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(16.dp)
                .statusBarsPadding()
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Settings",
                tint = Color.White.copy(alpha = 0.6f),
                modifier = Modifier.size(32.dp)
            )
        }

        // ⚙️ Settings Dialog
        if (showSettingsDialog) {
            AlertDialog(
                onDismissRequest = { showSettingsDialog = false },
                containerColor = Color(0xFF131722), // Darker consistent background
                title = { Text("Ajustes", color = Color.White, fontWeight = FontWeight.Bold) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        // 1. Min Brightness Item
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text("Brillo mínimo", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Establece el brillo del sistema al mínimo cuando la app está activa.", 
                                    color = Color.Gray, 
                                    fontSize = 13.sp, 
                                    lineHeight = 18.sp
                                )
                            }
                            Switch(
                                checked = minBrightnessEnabled,
                                onCheckedChange = { isChecked ->
                                    if (isChecked) {
                                        if (Settings.System.canWrite(context)) {
                                            minBrightnessEnabled = true
                                            prefs.edit().putBoolean("PREF_MIN_BRIGHTNESS", true).apply()
                                        } else {
                                            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                                                data = Uri.parse("package:${context.packageName}")
                                            }
                                            writeSettingsLauncher.launch(intent)
                                            android.widget.Toast.makeText(context, "Se requiere permiso para modificar el brillo", android.widget.Toast.LENGTH_LONG).show()
                                        }
                                    } else {
                                        minBrightnessEnabled = false
                                        prefs.edit().putBoolean("PREF_MIN_BRIGHTNESS", false).apply()
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFF2563EB),
                                    uncheckedThumbColor = Color.LightGray,
                                    uncheckedTrackColor = Color(0xFF333A4D)
                                )
                            )
                        }

                        HorizontalDivider(color = Color(0xFF252A36), thickness = 1.dp)

                        // 2. Blue Light Filter Item
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
                                Text("Filtro de Luz Azul", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Añade un tono cálido para proteger la vista y mejorar el sueño.", 
                                    color = Color.Gray, 
                                    fontSize = 13.sp, 
                                    lineHeight = 18.sp
                                )
                            }
                            Switch(
                                checked = blueLightEnabled,
                                onCheckedChange = { isChecked ->
                                    blueLightEnabled = isChecked
                                    prefs.edit().putBoolean("PREF_BLUE_LIGHT", isChecked).apply()
                                    // Notify Service
                                    val intent = Intent("com.jhosue.nightvision.ACTION_UPDATE_SETTINGS")
                                    context.sendBroadcast(intent)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFF2563EB),
                                    uncheckedThumbColor = Color.LightGray,
                                    uncheckedTrackColor = Color(0xFF333A4D)
                                )
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSettingsDialog = false }) {
                        Text("Cerrar", color = Color(0xFF2563EB), fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    }
}

@Composable
fun StartButton(onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Box(
            modifier = Modifier
                .size(220.dp)
                .shadow(
                    elevation = 40.dp,
                    shape = CircleShape,
                    ambientColor = Color(0xFF2563EB).copy(alpha = 0.5f),
                    spotColor = Color(0xFF2563EB).copy(alpha = 0.3f)
                )
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF1E3A5F), Color(0xFF0F1A2E))
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "🌙", fontSize = 80.sp)
        }

        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF2563EB),
                contentColor = Color.White
            ),
            modifier = Modifier.widthIn(min = 200.dp).height(56.dp)
        ) {
            Text(text = "TAP TO START", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
        }
    }
}

@Composable
fun PermissionCard(
    missingOverlay: Boolean,
    missingNotification: Boolean,
    onGrantClick: () -> Unit
) {
    val title = when {
        missingOverlay -> "Overlay Permission"
        missingNotification -> "Notification Permission"
        else -> "Permission Required"
    }

    val description = when {
        missingOverlay -> "To dim your screen below system limits, Night Shade needs permission to draw over other apps."
        missingNotification -> "To keep the dimmer active and accessible, Night Shade needs to show a persistent notification."
        else -> "Please grant the necessary permissions to use Night Shade."
    }

    Card(
        modifier = Modifier.fillMaxWidth(0.88f).shadow(20.dp, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1A1F2E))
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(48.dp).background(Color(0xFFFF6B35).copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "⚠️", fontSize = 24.sp)
                }
                Text(text = title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Text(text = description, fontSize = 15.sp, color = Color(0xFFB0B8C1), lineHeight = 22.sp)
            Button(
                onClick = onGrantClick,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "Grant Permission", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Icon(imageVector = Icons.Default.Check, contentDescription = "Arrow", modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
