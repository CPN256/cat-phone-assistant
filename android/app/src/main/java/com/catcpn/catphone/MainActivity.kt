package com.catcpn.catphone

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

private val Neon = Color(0xFF9CFF42)
private val Deep = Color(0xFF050806)

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.RECORD_AUDIO] == true) startCatService()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var listening by remember { mutableStateOf(VoiceService.running) }
            var floatingEnabled by remember { mutableStateOf(Settings.canDrawOverlays(this@MainActivity)) }
            var cinematic by remember { mutableStateOf(intent.getBooleanExtra("cat_wake", false)) }
            var booting by remember { mutableStateOf(true) }
            var celebrating by remember { mutableStateOf(false) }
            var catMessage by remember { mutableStateOf("I am CAT, your guardian assistant. I am here and listening when you enable me.") }
            val context = LocalContext.current

            DisposableEffect(context) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, event: Intent?) {
                        catMessage = event?.getStringExtra("message") ?: "Task completed. Great work!"
                        celebrating = event?.getBooleanExtra("completed", false) ?: false
                    }
                }
                val filter = IntentFilter("com.catcpn.catphone.CAT_UPDATE")
                ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                onDispose { context.unregisterReceiver(receiver) }
            }
            LaunchedEffect(Unit) { delay(1600); booting = false; if (Settings.canDrawOverlays(this@MainActivity)) startFloatingCat() }
            LaunchedEffect(celebrating) {
                if (celebrating) { delay(2600); celebrating = false }
            }

            val motion by rememberInfiniteTransition(label = "guardian-motion").animateFloat(
                initialValue = -12f, targetValue = 12f,
                animationSpec = infiniteRepeatable(tween(if (celebrating) 260 else 1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "guardian-float"
            )
            val pulse by rememberInfiniteTransition(label = "guardian-pulse").animateFloat(
                initialValue = 0.96f, targetValue = 1.04f,
                animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "pulse"
            )
            MaterialTheme(colorScheme = darkColorScheme(primary = Neon, background = Deep, surface = Color(0xFF101811))) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF193321), Deep, Color.Black)))) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 26.dp).align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("CAT", color = Neon, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 8.sp)
                        Spacer(Modifier.height(14.dp))
                        Box(Modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(210.dp).background(Color(0x331BFF55), CircleShape), contentAlignment = Alignment.Center) {
                                Image(
                                    painter = painterResource(id = R.drawable.cat_face),
                                    contentDescription = "Guardian CAT animated companion",
                                    modifier = Modifier.size(190.dp)
                                        .graphicsLayer {
                                            translationX = if (celebrating) motion * 8 else motion
                                            translationY = if (celebrating) motion * 3 else motion * 0.7f
                                            rotationZ = if (celebrating) motion * 2.5f else motion * 0.12f
                                            scaleX = pulse
                                            scaleY = pulse
                                        }
                                )
                            }
                            if (celebrating) {
                                Text("✦  ✧  ✦", color = Neon, fontSize = 28.sp, modifier = Modifier.align(Alignment.TopCenter))
                                Text("✧  ✦  ✧", color = Neon, fontSize = 24.sp, modifier = Modifier.align(Alignment.BottomCenter))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            when { booting -> "AWAKENING THE GUARDIAN"; celebrating -> "MISSION COMPLETE!"; cinematic -> "CAT IS HERE"; else -> "YOUR GUARDIAN CAT" },
                            color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(14.dp))
                        Surface(color = Color(0xCC102015), shape = RoundedCornerShape(20.dp), tonalElevation = 3.dp) {
                            Text(
                                if (booting) "Guardian systems online." else catMessage,
                                color = Color(0xFFE2F6DF), fontSize = 14.sp,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                            )
                        }
                        Spacer(Modifier.height(20.dp))
                        Text(if (listening) "VOICE ACTIVATION IS ON" else "VOICE ACTIVATION IS OFF", color = if (listening) Neon else Color(0xFFB8C9B7), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = {
                            if (listening) {
                                stopService(Intent(this@MainActivity, VoiceService::class.java))
                                listening = false
                                catMessage = "Voice listening is paused. Tap enable whenever you want me."
                            } else requestVoicePermission()
                        }) { Text(if (listening) "PAUSE VOICE LISTENING" else "ENABLE VOICE LISTENING") }
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = {
                            celebrating = true
                            catMessage = "Task complete! That deserves a celebration!"
                        }) { Text("Preview task-complete celebration") }
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { if (Settings.canDrawOverlays(this@MainActivity)) { startFloatingCat(); floatingEnabled = true } else startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))) }) { Text(if (floatingEnabled) "GUARDIAN CAT IS FLOATING" else "ENABLE FLOATING GUARDIAN") }
                        OutlinedButton(onClick = { stopService(Intent(this@MainActivity, FloatingCatService::class.java)); floatingEnabled = false }) { Text("HIDE FLOATING CAT") }
                        Spacer(Modifier.height(8.dp))
                        Text("Give CAT a task. It will carry out supported commands and report the result.", color = Color(0xFF8FA18F), fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Microphone use stays visible in Android's foreground-service notification. CAT cannot wake a powered-off phone or bypass the lock screen.", color = Color(0xFF8FA18F), fontSize = 11.sp)
                    }
                }
            }
        }
    }

    override fun onResume() { super.onResume(); if (Settings.canDrawOverlays(this)) startFloatingCat() }

    private fun startFloatingCat() { if (Settings.canDrawOverlays(this)) startService(Intent(this, FloatingCatService::class.java)) }

    private fun requestVoicePermission() {
        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = permissions.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) startCatService() else permissionLauncher.launch(missing.toTypedArray())
    }

    private fun startCatService() {
        ContextCompat.startForegroundService(this, Intent(this, VoiceService::class.java))
    }
}
