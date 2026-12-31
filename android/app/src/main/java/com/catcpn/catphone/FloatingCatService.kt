package com.catcpn.catphone

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import kotlin.math.abs

class FloatingCatService : Service() {
    private lateinit var windowManager: WindowManager
    private var hero: FrameLayout? = null
    private var status: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var downX = 0f
    private var downY = 0f
    private var startX = 0
    private var startY = 0
    private var dragged = false

    private val updates = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val done = intent?.getBooleanExtra("completed", false) ?: false
            status?.text = if (done) "DONE" else "CAT"
            hero?.animate()?.cancel()
            hero?.animate()?.rotation(if (done) 360f else 0f)
                ?.scaleX(if (done) 1.16f else 1f)?.scaleY(if (done) 1.16f else 1f)
                ?.setDuration(850)?.start()
            if (done) hero?.postDelayed({
                status?.text = "CAT"
                hero?.animate()?.rotation(0f)?.scaleX(1f)?.scaleY(1f)?.setDuration(350)?.start()
            }, 1800)
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        buildHero()
        ContextCompat.registerReceiver(this, updates, IntentFilter("com.catcpn.catphone.CAT_UPDATE"), ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    private fun buildHero() {
        val root = FrameLayout(this)
        val cat = ImageView(this).apply {
            setImageResource(R.drawable.cat_guardian_hero)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Guardian CAT superhero"
            setColorFilter(Color.WHITE, android.graphics.PorterDuff.Mode.SRC_ATOP)
            clearColorFilter()
            elevation = dp(12).toFloat()
        }
        root.addView(cat, FrameLayout.LayoutParams(dp(76), dp(76), Gravity.CENTER))
        val label = TextView(this).apply {
            text = "CAT"
            setTextColor(Color.rgb(156, 255, 66))
            textSize = 9f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setShadowLayer(8f, 0f, 0f, Color.GREEN)
        }
        root.addView(label, FrameLayout.LayoutParams(dp(76), dp(14), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        status = label

        root.setOnTouchListener { _, event ->
            val p = params ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX; downY = event.rawY
                    startX = p.x; startY = p.y; dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downX).toInt()
                    val dy = (event.rawY - downY).toInt()
                    if (abs(dx) > dp(4) || abs(dy) > dp(4)) dragged = true
                    p.x = startX + dx; p.y = startY + dy
                    try { windowManager.updateViewLayout(root, p) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!dragged) startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    true
                }
                else -> true
            }
        }

        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        val layout = WindowManager.LayoutParams(
            dp(82), dp(92), type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = dp(18); y = dp(180) }
        params = layout; hero = root
        windowManager.addView(root, layout)
        root.alpha = 0f
        root.translationY = dp(-90).toFloat()
        root.animate().alpha(1f).translationY(0f).setDuration(850).start()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onDestroy() {
        try { unregisterReceiver(updates) } catch (_: Exception) {}
        hero?.let { try { windowManager.removeView(it) } catch (_: Exception) {} }
        hero = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
