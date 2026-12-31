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
        var normalized = phrase
            .replace(Regex("^(hey\\s+)?cat[,:]?\\s*"), "")
        val politePrefix = Regex("^(please\\s+|can you please\\s+|could you please\\s+|can you\\s+|could you\\s+|would you\\s+|i want you to\\s+)+")
        repeat(3) { normalized = normalized.replace(politePrefix, "") }
        normalized = normalized
            .replace(Regex("^(open|launch|start|run) the app\\s+"), "$1 ")
            .replace(Regex("\\s+(please|for me|now)$"), "")
            .trim()
        if (normalized.isNotBlank()) processCommand(normalized)
        if (running) scheduleRestart()
    }

    // Route only clearly actionable, locally supported phone commands to Android.
    // Questions, explanations, writing requests and general conversation go to Gemini.
    private fun isPhoneCommand(command: String): Boolean {
        val c = command.trim().lowercase(Locale.ROOT)
        return c.startsWith("open ") ||
            c.startsWith("launch ") ||
            c.startsWith("start app ") ||
            c.startsWith("run app ") ||
            c.startsWith("search for ") ||
            c.startsWith("search the web for ") ||
            c.startsWith("google ") ||
            c.startsWith("look up ") ||
            c.startsWith("open website ") ||
            c.startsWith("go to ") ||
            c.startsWith("visit ") ||
            c.startsWith("call ") ||
            c.startsWith("phone ") ||
            c.startsWith("text message ") ||
            c.startsWith("send sms ") ||
            c.startsWith("share on whatsapp ") ||
            c.startsWith("whatsapp ") ||
            c.startsWith("set alarm ") ||
            c.startsWith("wake me at ") ||
            c.startsWith("set timer ") ||
            c.startsWith("start timer ") ||
            c.startsWith("navigate to ") ||
            c.startsWith("directions to ") ||
            c.startsWith("find directions to ") ||
            c.startsWith("weather ") ||
            c.startsWith("take a note ") ||
            c.startsWith("note ") ||
            c.startsWith("remember this ") ||
            c.startsWith("email ") ||
            c.startsWith("compose email ") ||
            c.startsWith("add calendar event ") ||
            c.startsWith("create calendar event ") ||
            c == "battery status" ||
            c.contains("battery level") ||
            c == "how much battery" ||
            c == "time" || c.contains("what time") ||
            c == "date" || c.contains("what date") || c.contains("what day") ||
            c.contains("volume up") || c.contains("turn up the volume") || c == "increase volume" ||
            c.contains("volume down") || c.contains("turn down the volume") || c == "decrease volume" ||
            c.contains("mute volume") || c == "mute" || c.contains("unmute") ||
            c.contains("turn on flashlight") || c.contains("switch on flashlight") ||
            c.contains("turn flashlight on") || c.contains("switch flashlight on") || c == "torch on" ||
            c.contains("turn off flashlight") || c.contains("switch off flashlight") ||
            c.contains("turn flashlight off") || c.contains("switch flashlight off") || c == "torch off" ||
            c.contains("open camera") || c.contains("open calculator") ||
            c.contains("wifi settings") || c.contains("wi-fi settings") ||
            c.contains("bluetooth settings") || c.contains("display settings") ||
            c.contains("screen settings") || c.contains("sound settings") ||
            c.contains("battery settings") || c.contains("location settings") ||
            c.contains("notification settings") || c.contains("open settings") || c == "settings" ||
            c.contains("go home") || c == "home screen" ||
            c == "help" || c.contains("what can you do") || c.contains("list commands") ||
            c.contains("stop listening") || c.contains("stop background listening") ||
            c.contains("hello cat") || c == "hey cat" || c == "wake up cat"
    }

    private fun processCommand(command: String) {
        if (!isPhoneCommand(command)) {
            askOnlineBrain(command)
            return
        }
        when {
            command.contains("hello cat") || command == "hey cat" || command == "wake up cat" -> wakeCat()
            command.contains("stop listening") || command.contains("stop background listening") -> { updateStatus("Voice listening is now stopped."); stopSelf() }
            command.startsWith("open ") -> openInstalledApp(command.removePrefix("open ").trim())
            command.startsWith("launch ") -> openInstalledApp(command.removePrefix("launch ").trim())
            command.startsWith("start app ") -> openInstalledApp(command.removePrefix("start app ").trim())
            command.startsWith("run app ") -> openInstalledApp(command.removePrefix("run app ").trim())
            command.startsWith("start ") -> openInstalledApp(command.removePrefix("start ").trim())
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
            command.startsWith("set alarm ") || command.startsWith("wake me at ") -> setAlarm(command)
            command.startsWith("set timer ") || command.startsWith("start timer ") -> setTimer(command)
            command.startsWith("navigate to ") || command.startsWith("directions to ") || command.startsWith("find directions to ") -> openMaps(command.substringAfter(" to ").trim())
            command.startsWith("weather ") || command.startsWith("what is the weather") || command.startsWith("what's the weather") -> searchWeb(command)
            command.startsWith("take a note ") || command.startsWith("note ") || command.startsWith("remember this ") -> createNote(command.substringAfter(" ").trim())
            command.startsWith("email ") || command.startsWith("compose email ") -> composeEmail(command.substringAfter("email ").trim())
            command.startsWith("add calendar event ") || command.startsWith("create calendar event ") -> addCalendarEvent(command.substringAfter("event ").trim())
            command.contains("battery level") || command == "battery status" || command == "how much battery" -> reportBattery()
            command.contains("what time") || command == "time" -> updateStatus("It is " + java.text.SimpleDateFormat("h:mm a", Locale.getDefault()).format(java.util.Date()))
            command.contains("what date") || command.contains("what day") || command == "date" -> updateStatus("Today is " + java.text.SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault()).format(java.util.Date()))
            command.contains("volume up") || command.contains("turn up the volume") || command == "increase volume" -> changeVolume(AudioManager.ADJUST_RAISE, "Volume increased.")
            command.contains("volume down") || command.contains("turn down the volume") || command == "decrease volume" -> changeVolume(AudioManager.ADJUST_LOWER, "Volume decreased.")
            command.contains("mute volume") || command == "mute" -> changeVolume(AudioManager.ADJUST_MUTE, "Media volume muted.")
            command.contains("unmute") -> changeVolume(AudioManager.ADJUST_UNMUTE, "Media volume unmuted.")
            command.contains("turn on flashlight") || command.contains("switch on flashlight") || command.contains("turn flashlight on") || command.contains("switch flashlight on") || command == "torch on" -> setFlashlight(true)
            command.contains("turn off flashlight") || command.contains("switch off flashlight") || command.contains("turn flashlight off") || command.contains("switch flashlight off") || command == "torch off" -> setFlashlight(false)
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
            else -> askOnlineBrain(command)
        }
    }

    private fun askOnlineBrain(command: String) {
        updateStatus("Thinking with CAT's online brain...")
        CatBrainClient.ask(command) { answer, error ->
            updateStatus(answer ?: error ?: "CAT could not answer that request right now.")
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

    private fun setAlarm(command: String) {
        val timeText = command.substringAfter(" at ", "").ifBlank { command.substringAfter("alarm for ", "") }.trim()
        val match = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?", RegexOption.IGNORE_CASE).find(timeText)
        if (match == null) { updateStatus("Say, for example, set alarm for 6:30 AM."); return }
        var hour = match.groupValues[1].toIntOrNull() ?: return
        val minute = match.groupValues[2].toIntOrNull() ?: 0
        val meridiem = match.groupValues[3].lowercase(Locale.ROOT)
        if (minute !in 0..59 || hour !in 1..12) { updateStatus("That alarm time is not valid."); return }
        if (meridiem == "pm" && hour < 12) hour += 12
        if (meridiem == "am" && hour == 12) hour = 0
        try {
            val intent = Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
                .putExtra(android.provider.AlarmClock.EXTRA_HOUR, hour)
                .putExtra(android.provider.AlarmClock.EXTRA_MINUTES, minute)
                .putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, "CAT reminder")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            updateStatus("Alarm screen opened for your review. Save it in your clock app.", true)
        } catch (_: Exception) { updateStatus("I couldn't open the alarm app.") }
    }

    private fun setTimer(command: String) {
        val amount = Regex("(\\d+)").find(command)?.value?.toIntOrNull()
        if (amount == null || amount <= 0) { updateStatus("Say, for example, set timer for 5 minutes."); return }
        val seconds = when {
            command.contains("hour") -> amount * 3600
            command.contains("second") -> amount
            else -> amount * 60
        }
        try {
            startActivity(Intent(android.provider.AlarmClock.ACTION_SET_TIMER)
                .putExtra(android.provider.AlarmClock.EXTRA_LENGTH, seconds)
                .putExtra(android.provider.AlarmClock.EXTRA_MESSAGE, "CAT timer")
                .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, false)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            updateStatus("Timer screen opened. Confirm the timer in your clock app.", true)
        } catch (_: Exception) { updateStatus("I couldn't open the timer app.") }
    }

    private fun openMaps(place: String) {
        if (place.isBlank()) { updateStatus("Tell me where you want directions to."); return }
        openUrl("geo:0,0?q=" + URLEncoder.encode(place, "UTF-8"), "Opening map directions for $place.")
    }

    private fun createNote(note: String) {
        if (note.isBlank()) { updateStatus("Tell me what you want to put in the note."); return }
        try {
            startActivity(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "Note from CAT")
                .putExtra(Intent.EXTRA_TEXT, note)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            updateStatus("Your note is ready to save in an app you choose.", true)
        } catch (_: Exception) { updateStatus("I couldn't open an app to save that note.") }
    }

    private fun composeEmail(details: String) {
        try {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
                .putExtra(Intent.EXTRA_SUBJECT, "Message prepared with CAT")
                .putExtra(Intent.EXTRA_TEXT, details)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            updateStatus("Email draft opened. Add the recipient, review, and send it yourself.", true)
        } catch (_: Exception) { updateStatus("No email app is available.") }
    }

    private fun addCalendarEvent(title: String) {
        if (title.isBlank()) { updateStatus("Tell me the event title."); return }
        try {
            startActivity(Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI)
                .putExtra(android.provider.CalendarContract.Events.TITLE, title)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            updateStatus("Calendar event form opened. Add the date and time, then save it.", true)
        } catch (_: Exception) { updateStatus("No calendar app is available.") }
    }

    private fun reportBattery() {
        val manager = getSystemService(BATTERY_SERVICE) as android.os.BatteryManager
        val level = manager.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY)
        updateStatus(if (level in 0..100) "Battery level is $level percent." else "Battery level is unavailable.")
    }

    private fun showHelp() {
        updateStatus("CAT commands: open an app; search for something; visit a website; call a number to open the dialer; prepare SMS or WhatsApp text; set alarm for 6:30 AM; set timer for 5 minutes; navigate to a place; check weather by searching; take a note; compose email; add calendar event; check battery; control flashlight and media volume; open settings; ask time or date; say stop listening.")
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
        android.os.Handler(mainLooper).postDelayed({ restarting = false; if (running) beginRecognition() }, 450)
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
