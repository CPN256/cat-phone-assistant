package com.catcpn.catphone

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
            var cinematic by remember { mutableStateOf(intent.getBooleanExtra("cat_wake", false)) }
            var booting by remember { mutableStateOf(true) }
            LaunchedEffect(Unit) { delay(1600); booting = false }
            val pulse by rememberInfiniteTransition(label = "cat-pulse").animateFloat(
                initialValue = 0.94f, targetValue = 1.06f,
                animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "pulse"
            )
            MaterialTheme(colorScheme = darkColorScheme(primary = Neon, background = Deep, surface = Color(0xFF101811))) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF142719), Deep, Color.Black)))) {
                    Column(Modifier.fillMaxWidth().padding(24.dp).align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("CAT", color = Neon, fontSize = 18.sp, fontWeight = FontWeight.Black, letterSpacing = 8.sp)
                        Spacer(Modifier.height(22.dp))
                        Box(Modifier.size(190.dp).scale(if (cinematic || booting) pulse else 1f).background(Color(0xFF132817), CircleShape), contentAlignment = Alignment.Center) {
                            Image(painter = painterResource(id = R.drawable.cat_face), contentDescription = "CAT neon face", modifier = Modifier.size(166.dp))
                        }
                        Spacer(Modifier.height(24.dp))
                        Text(when { booting -> "INITIALIZING CAT"; cinematic -> "CAT IS AWAKE"; else -> "YOUR COMMAND CENTRE" }, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(if (booting) "Waking your personal assistant..." else if (listening) "Wake phrase monitoring is active" else "Tap below to enable voice activation", color = Color(0xFFB8C9B7))
                        Spacer(Modifier.height(28.dp))
                        Button(onClick = {
                            if (listening) {
                                stopService(Intent(this@MainActivity, VoiceService::class.java))
                                listening = false
                            } else requestVoicePermission()
                        }) { Text(if (listening) "STOP BACKGROUND LISTENING" else "ENABLE BACKGROUND LISTENING") }
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = { cinematic = false }) { Text("Reset CAT display") }
                        Spacer(Modifier.height(18.dp))
                        Text("Say “Hello CAT” to trigger a wake notification. Tap that notification to open this cinematic screen.", color = Color(0xFF8FA18F), fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Microphone use is visible in Android’s foreground-service notification. CAT cannot wake a powered-off phone or bypass the lock screen.", color = Color(0xFF8FA18F), fontSize = 11.sp)
                    }
                }
            }
        }
    }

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
