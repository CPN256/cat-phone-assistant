package com.catcpn.catphone

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

private val Neon = Color(0xFF9CFF42)
private val Deep = Color(0xFF050806)
private val Panel = Color(0xE6101B13)

class MainActivity : ComponentActivity() {
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result[Manifest.permission.RECORD_AUDIO] == true) startCatService()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var listening by remember { mutableStateOf(VoiceService.running) }
            var floatingEnabled by remember { mutableStateOf(Settings.canDrawOverlays(this@MainActivity)) }
            var catMessage by remember { mutableStateOf("Guardian online. Enable voice listening to give CAT spoken commands.") }
            var celebrating by remember { mutableStateOf(false) }
            val context = this@MainActivity

            DisposableEffect(context) {
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(ctx: Context?, event: Intent?) {
                        catMessage = event?.getStringExtra("message") ?: "Task update received."
                        celebrating = event?.getBooleanExtra("completed", false) ?: false
                        listening = VoiceService.running
                    }
                }
                ContextCompat.registerReceiver(context, receiver, IntentFilter("com.catcpn.catphone.CAT_UPDATE"), ContextCompat.RECEIVER_NOT_EXPORTED)
                onDispose { context.unregisterReceiver(receiver) }
            }
            LaunchedEffect(Unit) { delay(400); floatingEnabled = Settings.canDrawOverlays(context); if (floatingEnabled) startFloatingCat() }
            LaunchedEffect(celebrating) { if (celebrating) { delay(2400); celebrating = false } }

            MaterialTheme(colorScheme = darkColorScheme(primary = Neon, background = Deep, surface = Panel)) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF173321), Deep, Color.Black)))) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("CAT", color = Neon, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
                                Text("PERSONAL COMMAND CENTRE", color = Color(0xFFB4CBB8), fontSize = 10.sp, letterSpacing = 2.sp)
                            }
                            Surface(color = if (listening) Color(0xFF244B24) else Color(0xFF282D29), shape = RoundedCornerShape(30.dp)) {
                                Text(if (listening) "● LISTENING" else "● STANDBY", color = if (listening) Neon else Color.LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                            }
                        }

                        Spacer(Modifier.height(18.dp))
                        Surface(color = Color(0x5522FF66), shape = RoundedCornerShape(26.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Image(
                                    painter = painterResource(R.drawable.cat_guardian_real),
                                    contentDescription = "The Guardian CAT superhero",
                                    modifier = Modifier.size(178.dp)
                                )
                                Text(if (celebrating) "MISSION COMPLETE" else "THE GUARDIAN", color = Neon, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                                Text("Your assistant. Your commands. Your control.", color = Color(0xFFD5E5D8), fontSize = 11.sp)
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text("SYSTEM STATUS", color = Neon, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                                Spacer(Modifier.height(8.dp))
                                Text(catMessage, color = Color.White, fontSize = 14.sp)
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("VOICE", color = Color(0xFF9EB3A2), fontSize = 10.sp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (listening) "ACTIVE" else "PAUSED", color = if (listening) Neon else Color.LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.weight(1f))
                                    Text("FLOATING GUARDIAN", color = Color(0xFF9EB3A2), fontSize = 10.sp)
                                    Spacer(Modifier.width(7.dp))
                                    Text(if (floatingEnabled) "ON" else "OFF", color = if (floatingEnabled) Neon else Color.LightGray, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = { if (listening) { stopService(Intent(this@MainActivity, VoiceService::class.java)); listening = false; catMessage = "Voice listening paused." } else requestVoicePermission() },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Neon, contentColor = Color.Black),
                            shape = RoundedCornerShape(16.dp)
                        ) { Text(if (listening) "PAUSE VOICE LISTENING" else "ACTIVATE CAT VOICE", fontWeight = FontWeight.Black) }

                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = {
                                if (floatingEnabled) {
                                    stopService(Intent(this@MainActivity, FloatingCatService::class.java))
                                    floatingEnabled = false
                                } else if (Settings.canDrawOverlays(this@MainActivity)) {
                                    startFloatingCat()
                                    floatingEnabled = true
                                } else {
                                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) { Text(if (floatingEnabled) "STOP FLOATING GUARDIAN" else "ENABLE FLOATING GUARDIAN") }

                        Spacer(Modifier.height(20.dp))
                        Text("QUICK ACTIONS", color = Neon, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, modifier = Modifier.align(Alignment.Start))
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            QuickAction("WEB SEARCH", Modifier.weight(1f)) { openSearch() }
                            QuickAction("PHONE", Modifier.weight(1f)) { openDialer() }
                            QuickAction("SETTINGS", Modifier.weight(1f)) { openSettings() }
                        }
                        Spacer(Modifier.height(9.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            QuickAction("WHATSAPP", Modifier.weight(1f)) { openApp("com.whatsapp") }
                            QuickAction("CAMERA", Modifier.weight(1f)) { openApp("com.sec.android.app.camera") }
                            QuickAction("MESSAGES", Modifier.weight(1f)) { openApp("com.google.android.apps.messaging") }
                        }

                        Spacer(Modifier.height(20.dp))
                        Surface(color = Panel, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text("VOICE COMMANDS", color = Neon, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                                Spacer(Modifier.height(8.dp))
                                Text("“CAT, open YouTube”   •   “Search for today's news”\n“Open website catcpn.cc.cd”   •   “Turn volume up”\n“Open Wi-Fi settings”   •   “Call 07…”\n“WhatsApp …”   •   “What time is it?”", color = Color(0xFFD5E5D8), fontSize = 12.sp, lineHeight = 21.sp)
                                Spacer(Modifier.height(8.dp))
                                Text("For calls and messages, CAT opens the dialler or a draft for you to review. You confirm before anything is sent.", color = Color(0xFF93A695), fontSize = 10.sp)
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text("Microphone listening is user-controlled and shown by Android's foreground notification. CAT cannot bypass Android security or wake a powered-off phone.", color = Color(0xFF829586), fontSize = 10.sp, lineHeight = 16.sp)
                        Spacer(Modifier.height(20.dp))
                    }
                }
            }
        }
    }

    @Composable
    private fun QuickAction(label: String, modifier: Modifier = Modifier, action: () -> Unit) {
        OutlinedButton(onClick = action, modifier = modifier.height(46.dp), contentPadding = PaddingValues(horizontal = 4.dp), shape = RoundedCornerShape(13.dp)) {
            Text(label, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }

    private fun openSearch() {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Exception) { android.widget.Toast.makeText(this, "No browser is available.", android.widget.Toast.LENGTH_SHORT).show() }
    }
    private fun openDialer() { try { startActivity(Intent(Intent.ACTION_DIAL)) } catch (_: Exception) {} }
    private fun openSettings() { try { startActivity(Intent(Settings.ACTION_SETTINGS)) } catch (_: Exception) {} }
    private fun openApp(packageName: String) {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        if (intent != null) startActivity(intent)
        else catAppMissing(packageName)
    }
    private fun catAppMissing(packageName: String) {
        android.widget.Toast.makeText(this, "That app is not installed or has a different package name.", android.widget.Toast.LENGTH_SHORT).show()
    }

    override fun onResume() { super.onResume(); if (Settings.canDrawOverlays(this)) startFloatingCat() }
    private fun startFloatingCat() { if (Settings.canDrawOverlays(this)) ContextCompat.startForegroundService(this, Intent(this, FloatingCatService::class.java)) }
    private fun requestVoicePermission() {
        val permissions = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= 33) permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        val missing = permissions.filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) startCatService() else permissionLauncher.launch(missing.toTypedArray())
    }
    private fun startCatService() { ContextCompat.startForegroundService(this, Intent(this, VoiceService::class.java)) }
}
