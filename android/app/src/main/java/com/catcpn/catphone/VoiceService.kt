package com.catcpn.catphone

import android.app.*
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.IBinder
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.app.NotificationCompat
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
        tts = TextToSpeech(applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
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
        if (!SpeechRecognizer.isRecognitionAvailable(this)) { updateStatus("Speech recognition is unavailable."); stopSelf(); return }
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
        val phrases = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
        val phrase = phrases.firstOrNull()?.lowercase(Locale.getDefault()).orEmpty()
        when {
            phrase.contains("hello cat") || phrase == "hey cat" -> wakeCat()
            phrase.contains("stop listening") || phrase.contains("stop background") -> { updateStatus("CAT voice listening stopped."); stopSelf(); return }
            phrase.startsWith("open ") -> openInstalledApp(phrase.removePrefix("open ").trim())
            phrase.startsWith("what time") -> updateStatus("It is " + java.text.SimpleDateFormat("h:mm a", Locale.getDefault()).format(java.util.Date()))
            phrase.startsWith("what date") || phrase.startsWith("what day") -> updateStatus("Today is " + java.text.SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(java.util.Date()))
            phrase == "help" || phrase.contains("what can you do") -> updateStatus("Try: Hello CAT, open [app name], what time is it, or stop listening.")
            phrase.isNotBlank() -> { /* Ignore unsupported speech instead of repeating the command. */ }
        }
        scheduleRestart()
    }

    private fun wakeCat() {
        val open = Intent(this, MainActivity::class.java).putExtra("cat_wake", true)
        val pending = PendingIntent.getActivity(this, 2, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, channelId).setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("CAT is awake").setContentText("Tap to open CAT's cinematic command centre.")
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).setContentIntent(pending).build()
        getSystemService(NotificationManager::class.java).notify(42, notification)
        speak("Hello. CAT is awake. How can I help you?")
        updateStatus("Wake phrase detected. Tap the CAT is awake notification to open CAT.")
    }

    private fun openInstalledApp(query: String) {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = try { packageManager.queryIntentActivities(launcher, PackageManager.MATCH_ALL) } catch (_: Exception) { emptyList() }
        val match = apps.firstOrNull { it.loadLabel(packageManager).toString().equals(query, true) }
            ?: apps.firstOrNull { it.loadLabel(packageManager).toString().contains(query, true) }
        if (match == null) { updateStatus("I could not find an installed app named " + query); return }
        val launch = packageManager.getLaunchIntentForPackage(match.activityInfo.packageName)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { startActivity(launch); updateStatus("Opening " + match.loadLabel(packageManager) + ". Task complete!", true) }
            catch (_: Exception) { updateStatus("Android blocked opening that app from the background. Open CAT and try again.") }
        }
    }

    private fun speak(message: String) {
        if (ttsReady) tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "cat-reply-${System.currentTimeMillis()}")
        else pendingSpeech = message
    }

    private fun updateStatus(message: String, completed: Boolean = false) {
        val update = Intent("com.catcpn.catphone.CAT_UPDATE").setPackage(packageName)
            .putExtra("message", message).putExtra("completed", completed)
        sendBroadcast(update)
        speak(message)
        val notification = NotificationCompat.Builder(this, channelId).setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("CAT voice assistant").setContentText(message.take(110)).setOngoing(true).build()
        getSystemService(NotificationManager::class.java).notify(41, notification)
    }

    private fun scheduleRestart() {
        if (restarting || !running) return
        restarting = true
        android.os.Handler(mainLooper).postDelayed({ restarting = false; if (running) beginRecognition() }, 650)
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
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
