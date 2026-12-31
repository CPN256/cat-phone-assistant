package com.catcpn.catphone

import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
import java.net.URLEncoder
import java.util.Locale

class VoiceService : Service(), RecognitionListener {
    private var recognizer: SpeechRecognizer? = null
    private var restarting = false
    private var tts: TextToSpeech? = null
    @Volatile private var ttsReady = false
    private var pendingSpeech: String? = null
    private val channelId = "cat_voice_status"
    companion object { @Volatile var running = false }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        startForeground(41, statusNotification())
        running = true
        tts = TextToSpeech(applicationContext) { result ->
            ttsReady = result == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.language = Locale.getDefault()
                pendingSpeech?.let { tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "cat-ready") }
                pendingSpeech = null
            }
        }
        beginRecognition()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (recognizer == null) beginRecognition()
        return START_STICKY
    }

    private fun createChannel() {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "CAT voice status", NotificationManager.IMPORTANCE_LOW)
            channel.description = "Shows when CAT's user-enabled microphone service is active."
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun statusNotification(): Notification {
        val open = PendingIntent.getActivity(this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(this, channelId).setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("CAT voice assistant is active")
            .setContentText("Microphone monitoring is on. Say “Hello CAT” or “Stop listening”.")
            .setContentIntent(open).setOngoing(true).setCategory(NotificationCompat.CATEGORY_SERVICE).build()
    }

    private fun beginRecognition() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { updateStatus("Speech recognition is unavailable on this device."); stopSelf(); return }
        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(this).also { it.setRecognitionListener(this) }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            recognizer?.startListening(intent)
        } catch (_: Exception) { scheduleRestart() }
    }

    override fun onResults(results: Bundle?) {
        val phrase = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()?.lowercase(Locale.getDefault()).orEmpty()
        val normalized = phrase
            .replace(Regex("^(hey\\s+)?cat[,:]?\\s*"), "")
            .replace(Regex("^(please\\s+)"), "")
        if (normalized.isNotBlank()) processCommand(normalized)
        if (running) scheduleRestart()
    }

    private fun processCommand(command: String) {
        when {
            command.contains("hello cat") || command == "hey cat" || command == "wake up cat" -> wakeCat()
            command.contains("stop listening") || command.contains("stop background listening") -> { updateStatus("Voice listening is now stopped."); stopSelf() }
            command.startsWith("open ") -> openInstalledApp(command.removePrefix("open ").trim())
            command.startsWith("launch ") -> openInstalledApp(command.removePrefix("launch ").trim())
            command.startsWith("search for ") -> searchWeb(command.removePrefix("search for ").trim())
            command.startsWith("search the web for ") -> searchWeb(command.removePrefix("search the web for ").trim())
            command.startsWith("google ") -> searchWeb(command.removePrefix("google ").trim())
            command.startsWith("look up ") -> searchWeb(command.removePrefix("look up ").trim())
            command.startsWith("open website ") -> openWebsite(command.removePrefix("open website ").trim())
            command.startsWith("go to ") -> openWebsite(command.removePrefix("go to ").trim())
            command.startsWith("visit ") -> openWebsite(command.removePrefix("visit ").trim())
            command.startsWith("call ") -> dial(command.removePrefix("call ").trim())
            command.startsWith("phone ") -> dial(command.removePrefix("phone ").trim())
            command.startsWith("text message ") -> composeSms(command.removePrefix("text message ").trim())
            command.startsWith("send sms ") -> composeSms(command.removePrefix("send sms ").trim())
            command.startsWith("share on whatsapp ") -> shareWhatsApp(command.removePrefix("share on whatsapp ").trim())
            command.startsWith("whatsapp ") -> shareWhatsApp(command.removePrefix("whatsapp ").trim())
            command.contains("what time") || command == "time" -> updateStatus("It is " + java.text.SimpleDateFormat("h:mm a", Locale.getDefault()).format(java.util.Date()))
            command.contains("what date") || command.contains("what day") || command == "date" -> updateStatus("Today is " + java.text.SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(java.util.Date()))
            command.contains("volume up") || command == "increase volume" -> changeVolume(AudioManager.ADJUST_RAISE, "Volume increased.")
            command.contains("volume down") || command == "decrease volume" -> changeVolume(AudioManager.ADJUST_LOWER, "Volume decreased.")
            command.contains("mute volume") || command == "mute" -> changeVolume(AudioManager.ADJUST_MUTE, "Media volume muted.")
            command.contains("unmute") -> changeVolume(AudioManager.ADJUST_UNMUTE, "Media volume unmuted.")
            command.contains("turn on flashlight") || command.contains("switch on flashlight") || command.contains("torch on") -> setFlashlight(true)
            command.contains("turn off flashlight") || command.contains("switch off flashlight") || command.contains("torch off") -> setFlashlight(false)
            command.contains("open camera") -> openInstalledApp("camera")
            command.contains("open calculator") -> openInstalledApp("calculator")
            command.contains("wifi settings") || command.contains("wi-fi settings") -> openSystem("android.settings.panel.action.WIFI", "Wi-Fi")
            command.contains("bluetooth settings") -> openSystem(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth")
            command.contains("display settings") || command.contains("screen settings") -> openSystem(android.provider.Settings.ACTION_DISPLAY_SETTINGS, "display")
            command.contains("sound settings") -> openSystem(android.provider.Settings.ACTION_SOUND_SETTINGS, "sound")
            command.contains("battery settings") -> openSystem(android.provider.Settings.ACTION_BATTERY_SAVER_SETTINGS, "battery")
            command.contains("location settings") -> openSystem(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS, "location")
            command.contains("notification settings") -> openSystem(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS, "notification")
            command.contains("open settings") || command == "settings" -> openSystem(android.provider.Settings.ACTION_SETTINGS, "system")
            command.contains("go home") || command == "home screen" -> goHome()
            command == "help" || command.contains("what can you do") || command.contains("list commands") -> showHelp()
            else -> updateStatus("I heard that request, but I don't have a safe working action for it yet. Say “CAT help” for supported commands.")
        }
    }

    private fun openInstalledApp(query: String) {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = try { packageManager.queryIntentActivities(launcher, PackageManager.MATCH_ALL) } catch (_: Exception) { emptyList() }
        val match = apps.firstOrNull { it.loadLabel(packageManager).toString().equals(query, true) }
            ?: apps.firstOrNull { it.loadLabel(packageManager).toString().contains(query, true) }
        if (match == null) { updateStatus("I couldn't find an installed app named $query."); return }
        val launch = packageManager.getLaunchIntentForPackage(match.activityInfo.packageName)
        if (launch != null) try {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(launch)
            updateStatus("Opened " + match.loadLabel(packageManager) + ".", true)
        } catch (_: Exception) { updateStatus("Android blocked opening that app from the background. Try again while CAT is open.") }
        else updateStatus("That app does not provide a launch screen.")
    }

    private fun searchWeb(query: String) {
        if (query.isBlank()) { updateStatus("Tell me what you want me to search for."); return }
        try {
            startActivity(Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", query).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            updateStatus("Searching the web for $query.", true)
        } catch (_: Exception) { openUrl("https://www.google.com/search?q=" + URLEncoder.encode(query, "UTF-8"), "Opening web search.") }
    }

    private fun openWebsite(raw: String) {
        val address = raw.replace(" ", "").let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }
        openUrl(address, "Opening $raw.")
    }

    private fun openUrl(url: String, message: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            updateStatus(message, true)
        } catch (_: Exception) { updateStatus("I couldn't open that website. Check the address and try again.") }
    }

    private fun dial(target: String) {
        try {
            val uri = if (target.matches(Regex("[+0-9() -]{5,}"))) Uri.fromParts("tel", target, null) else Uri.parse("tel:")
            startActivity(Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            updateStatus(if (uri.schemeSpecificPart.isNullOrBlank()) "Phone dialer opened. Choose a contact there." else "Dialer opened with the number. Review it and tap call when ready.", true)
        } catch (_: Exception) { updateStatus("I couldn't open the phone dialer.") }
    }

    private fun composeSms(text: String) {
        try {
            startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).putExtra("sms_body", text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            updateStatus("Your message draft is ready. Review it and press Send yourself.", true)
        } catch (_: Exception) { updateStatus("I couldn't open the messaging app.") }
    }

    private fun shareWhatsApp(text: String) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text); setPackage("com.whatsapp")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
            updateStatus("WhatsApp opened with your text. Choose the recipient and press Send yourself.", true)
        } catch (_: Exception) { updateStatus("WhatsApp isn't available. Use “text message” instead.") }
    }

    private fun openSystem(action: String, label: String) {
        try {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (action == android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS) intent.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
            startActivity(intent)
            updateStatus("Opened $label settings.", true)
        } catch (_: Exception) { updateStatus("That settings screen isn't available on this Android version.") }
    }

    private fun setFlashlight(enabled: Boolean) {
        try {
            val camera = getSystemService(CAMERA_SERVICE) as CameraManager
            val id = camera.cameraIdList.firstOrNull { camera.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            if (id == null) { updateStatus("This device has no available flashlight."); return }
            camera.setTorchMode(id, enabled)
            updateStatus(if (enabled) "Flashlight switched on." else "Flashlight switched off.", true)
        } catch (_: Exception) { updateStatus("Android could not change the flashlight. Check camera permission and device settings.") }
    }

    private fun changeVolume(direction: Int, message: String) {
        try {
            (getSystemService(AUDIO_SERVICE) as AudioManager).adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0)
            updateStatus(message, true)
        } catch (_: Exception) { updateStatus("Android did not allow the volume change.") }
    }

    private fun goHome() {
        try {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            updateStatus("Home screen opened.", true)
        } catch (_: Exception) { updateStatus("I couldn't open the home screen.") }
    }

    private fun showHelp() {
        updateStatus("I can open installed apps, search the web, visit websites, open system settings, adjust media volume, control the flashlight, tell the time and date, open the dialer, prepare SMS or WhatsApp drafts, and return to the home screen.")
    }

    private fun wakeCat() {
        val open = Intent(this, MainActivity::class.java).putExtra("cat_wake", true)
        val pending = PendingIntent.getActivity(this, 2, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, channelId).setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("CAT is awake").setContentText("Tap to open CAT's command centre.")
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).setContentIntent(pending).build()
        getSystemService(NotificationManager::class.java).notify(42, notification)
        updateStatus("CAT is awake. What would you like me to do?")
    }

    private fun speak(message: String) {
        if (ttsReady) tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "cat-reply-${System.currentTimeMillis()}")
        else pendingSpeech = message
    }

    private fun updateStatus(message: String, completed: Boolean = false) {
        sendBroadcast(Intent("com.catcpn.catphone.CAT_UPDATE").setPackage(packageName)
            .putExtra("message", message).putExtra("completed", completed))
        speak(message)
        val notification = NotificationCompat.Builder(this, channelId).setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle(if (completed) "CAT completed a task" else "CAT voice assistant")
            .setContentText(message.take(110)).setOngoing(true).build()
        getSystemService(NotificationManager::class.java).notify(41, notification)
    }

    private fun scheduleRestart() {
        if (restarting || !running) return
        restarting = true
        android.os.Handler(mainLooper).postDelayed({ restarting = false; if (running) beginRecognition() }, 1600)
    }

    override fun onError(error: Int) { scheduleRestart() }
    override fun onReadyForSpeech(params: Bundle?) {}
    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {}
    override fun onPartialResults(partialResults: Bundle?) {}
    override fun onEvent(eventType: Int, params: Bundle?) {}
    override fun onDestroy() {
        running = false
        recognizer?.cancel(); recognizer?.destroy(); recognizer = null
        tts?.stop(); tts?.shutdown(); tts = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
