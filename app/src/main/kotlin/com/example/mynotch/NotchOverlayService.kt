package com.example.mynotch

import android.accessibilityservice.AccessibilityService
import android.animation.*
import android.app.NotificationManager
import android.bluetooth.BluetoothDevice
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.hardware.camera2.CameraManager
import android.media.*
import android.media.session.PlaybackState
import android.os.*
import android.provider.MediaStore
import android.provider.Settings
import android.text.TextUtils
import android.view.*
import android.view.accessibility.AccessibilityEvent
import android.view.animation.OvershootInterpolator
import android.widget.*
import java.text.SimpleDateFormat
import java.util.*

class NotchOverlayService : AccessibilityService() {

    companion object {
        @Volatile private var instance: NotchOverlayService? = null
        fun onNotificationAdded(pkg: String, preview: String) {
            Handler(Looper.getMainLooper()).post { instance?.handleNotification(pkg, preview) }
        }
        fun clearNotification() {
            Handler(Looper.getMainLooper()).post { instance?.setIdleRing() }
        }
    }

    private lateinit var wm: WindowManager
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var container: LinearLayout
    private lateinit var controlsWrapper: LinearLayout
    private lateinit var bannerWrapper: LinearLayout
    private lateinit var bannerLeft: TextView
    private lateinit var bannerRight: TextView
    private lateinit var bannerGap: View
    private lateinit var leftScroll: HorizontalScrollView
    private lateinit var rightScroll: HorizontalScrollView
    private lateinit var leftRow: LinearLayout
    private lateinit var rightRow: LinearLayout
    private lateinit var controlsGap: View
    private lateinit var bg: GradientDrawable
    private lateinit var receiver: BroadcastReceiver

    private val handler = Handler(Looper.getMainLooper())
    private var blinkTask: Runnable? = null
    private var collapseTask: Runnable? = null
    private var ringSize = 0; private var expW = 0; private var expH = 0; private var stroke = 0; private var camY = 0; private var camGap = 0
    private var expanded = false; private var torchOn = false; private var ringColor = Color.TRANSPARENT

    override fun onServiceConnected() {
        super.onServiceConnected(); instance = this
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val d = resources.displayMetrics.density
        ringSize = (20 * d).toInt(); expW = (340 * d).toInt(); expH = (60 * d).toInt()
        stroke = (2 * d).toInt(); camGap = (48 * d).toInt(); camY = (28 * d).toInt()

        bg = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.TRANSPARENT); setStroke(stroke, ringColor) }
        leftRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL or Gravity.END; setPadding((6 * d).toInt(), 0, (4 * d).toInt(), 0) }
        rightRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL or Gravity.START; setPadding((4 * d).toInt(), 0, (6 * d).toInt(), 0) }
        leftScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; isFillViewport = true; layoutParams = LinearLayout.LayoutParams(0, -1, 1f); addView(leftRow) }
        rightScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; isFillViewport = true; layoutParams = LinearLayout.LayoutParams(0, -1, 1f); addView(rightRow) }
        controlsGap = View(this).apply { layoutParams = LinearLayout.LayoutParams(camGap, 1) }

        val lArr = arrowBtn("‹") { leftScroll.smoothScrollBy(-(100 * d).toInt(), 0); autoCollapse(7000) }
        val rArr = arrowBtn("›") { rightScroll.smoothScrollBy((100 * d).toInt(), 0); autoCollapse(7000) }
        controlsWrapper = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; visibility = View.GONE
            layoutParams = LinearLayout.LayoutParams(-1, -1)
            addView(lArr); addView(leftScroll); addView(controlsGap); addView(rightScroll); addView(rArr)
        }

        bannerLeft = TextView(this).apply { setTextColor(Color.WHITE); textSize = 12f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.END or Gravity.CENTER_VERTICAL; setPadding((14 * d).toInt(), 0, (6 * d).toInt(), 0); layoutParams = LinearLayout.LayoutParams(0, -1, 1f) }
        bannerGap = View(this).apply { layoutParams = LinearLayout.LayoutParams(camGap, 1) }
        bannerRight = TextView(this).apply { setTextColor(Color.parseColor("#CCFFFFFF")); textSize = 12f; maxLines = 1; ellipsize = TextUtils.TruncateAt.END; gravity = Gravity.START or Gravity.CENTER_VERTICAL; setPadding((6 * d).toInt(), 0, (14 * d).toInt(), 0); layoutParams = LinearLayout.LayoutParams(0, -1, 1f) }
        bannerWrapper = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; visibility = View.GONE; layoutParams = LinearLayout.LayoutParams(-1, -1); addView(bannerLeft); addView(bannerGap); addView(bannerRight); setOnClickListener { collapse() } }

        container = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; background = bg; addView(controlsWrapper); addView(bannerWrapper) }
        val gd = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean { if (expanded) collapse() else expandControls(); return true }
            override fun onDoubleTap(e: MotionEvent): Boolean { if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT); return true }
            override fun onLongPress(e: MotionEvent) { if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }
        })
        container.setOnTouchListener { _, e -> if (!expanded) { gd.onTouchEvent(e); true } else false }

        params = WindowManager.LayoutParams(ringSize, ringSize, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = (camY - ringSize / 2).coerceAtLeast(0)
            if (Build.VERSION.SDK_INT >= 28) layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        wm.addView(container, params)

        if (Build.VERSION.SDK_INT >= 30) {
            wm.currentWindowMetrics.windowInsets.displayCutout?.boundingRects?.firstOrNull()?.let { r ->
                ringSize = (maxOf(r.width(), r.height()) + (2 * d).toInt()) / 2; camGap = r.width() + (18 * d).toInt()
                bannerGap.layoutParams = LinearLayout.LayoutParams(camGap, 1)
                controlsGap.layoutParams = LinearLayout.LayoutParams(camGap, 1)
                camY = r.centerY(); params.width = ringSize; params.height = ringSize; params.y = (camY - ringSize / 2).coerceAtLeast(0)
                wm.updateViewLayout(container, params)
            }
        }
        receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context?, i: Intent?) {
                when (i?.action) {
                    Intent.ACTION_POWER_CONNECTED -> { ringColor = Color.parseColor("#00E676"); showBanner("⚡ Charging", "${(getSystemService(BATTERY_SERVICE) as BatteryManager).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%", "#00E676") }
                    Intent.ACTION_POWER_DISCONNECTED -> setIdleRing()
                    BluetoothDevice.ACTION_ACL_CONNECTED -> {
                        val name = try { if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) "Bluetooth" else @Suppress("DEPRECATION") i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)?.name ?: "Bluetooth" } catch (_: Exception) { "Bluetooth" }
                        showBanner("🎧 Connected", name, "#2979FF")
                    }
                }
            }
        }
        val f = IntentFilter().apply { addAction(Intent.ACTION_POWER_CONNECTED); addAction(Intent.ACTION_POWER_DISCONNECTED); addAction(BluetoothDevice.ACTION_ACL_CONNECTED) }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, f, RECEIVER_EXPORTED) else registerReceiver(receiver, f)
    }

    private fun handleNotification(pkg: String, preview: String) {
        val l = pkg.lowercase()
        ringColor = when {
            listOf("messaging", "whatsapp", "telegram", "discord", "signal", "mms").any { it in l } -> Color.parseColor("#00E676")
            listOf("dialer", "phone", "gm", "mail").any { it in l } -> Color.parseColor("#FF3B30")
            else -> Color.parseColor("#2979FF")
        }
        if (!expanded) { bg.setStroke(stroke, ringColor); startPulse() }
        if (preview.isNotBlank() && !expanded) {
            val p = preview.split(":", limit = 2)
            showBanner(p[0].trim(), p.getOrElse(1) { "" }.trim(), String.format("#%06X", 0xFFFFFF and ringColor))
        }
    }

    private fun showBanner(left: String, right: String, hex: String) {
        controlsWrapper.visibility = View.GONE; bannerLeft.text = left; bannerRight.text = right
        bannerWrapper.visibility = View.VISIBLE; toPill(Color.parseColor(hex)); autoCollapse(5500)
    }

    private fun expandControls() {
        bannerWrapper.visibility = View.GONE
        val p = getSharedPreferences("mynotch_prefs", MODE_PRIVATE)
        val am = getSystemService(AUDIO_SERVICE) as AudioManager
        val items = mutableListOf<View>()
        val mc = NotchNotificationService.getActiveMediaController()
        if (p.getBoolean("show_media", true) && mc?.playbackState?.state == PlaybackState.STATE_PLAYING) {
            items += readout((mc.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Playing").take(10))
            items += btn("⏮") { mc.transportControls.skipToPrevious() }
            items += btn("⏸") { mc.transportControls.pause(); collapse() }
            items += btn("⏭") { mc.transportControls.skipToNext() }
        }
        if (p.getBoolean("show_clock", false)) items += readout("🕒" + SimpleDateFormat("h:mm", Locale.getDefault()).format(Date()))
        if (p.getBoolean("show_battery", true)) items += readout("🔋" + (getSystemService(BATTERY_SERVICE) as BatteryManager).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + "%")
        if (p.getBoolean("show_battery_temp", false)) items += readout("${(registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f}°C")
        if (p.getBoolean("show_play_pause", false)) items += btn("⏯") { am.dispatchMediaKeyEvent(KeyEvent(0, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)); am.dispatchMediaKeyEvent(KeyEvent(1, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)) }
        if (p.getBoolean("show_vol_down", false)) items += btn("🔉") { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI) }
        if (p.getBoolean("show_vol_up", false)) items += btn("🔊") { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI) }
        if (p.getBoolean("show_ringer", false)) items += btn(when (am.ringerMode) { 2 -> "🔔"; 1 -> "📳"; else -> "🔕" }) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
            val next = when (am.ringerMode) { AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE; AudioManager.RINGER_MODE_VIBRATE -> if (nm.isNotificationPolicyAccessGranted) AudioManager.RINGER_MODE_SILENT else AudioManager.RINGER_MODE_NORMAL; else -> AudioManager.RINGER_MODE_NORMAL }
            try { am.ringerMode = next; showBanner("Ringer", when (next) { 2 -> "Ring"; 1 -> "Vibrate"; else -> "Silent" }, "#2979FF") } catch (_: Exception) { showBanner("DND Access", "Needed for Silent", "#FF3B30") }
        }
        if (p.getBoolean("show_torch", true)) items += btn("🔦") { try { val cm = getSystemService(CAMERA_SERVICE) as CameraManager; torchOn = !torchOn; cm.setTorchMode(cm.cameraIdList[0], torchOn) } catch (_: Exception) {} }
        if (p.getBoolean("show_snap", true)) items += btn("📸") { collapse(); handler.postDelayed({ if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT) }, 250) }
        if (p.getBoolean("show_lock", true)) items += btn("🔒") { if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) }
        if (p.getBoolean("show_notifications", false)) items += btn("🔔") { performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS); collapse() }
        if (p.getBoolean("show_quick_settings", false)) items += btn("⚙️") { performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS); collapse() }
        if (p.getBoolean("show_recents", false)) items += btn("▢") { performGlobalAction(GLOBAL_ACTION_RECENTS); collapse() }
        if (p.getBoolean("show_home", false)) items += btn("⌂") { performGlobalAction(GLOBAL_ACTION_HOME); collapse() }
        if (p.getBoolean("show_back", false)) items += btn("◁") { performGlobalAction(GLOBAL_ACTION_BACK) }
        if (p.getBoolean("show_split_screen", false)) items += btn("◧") { performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN); collapse() }
        if (p.getBoolean("show_power_menu", false)) items += btn("⏻") { performGlobalAction(GLOBAL_ACTION_POWER_DIALOG); collapse() }
        if (p.getBoolean("show_nfc", false)) items += btn("📶") { launch(Intent(Settings.ACTION_NFC_SETTINGS)) }
        if (p.getBoolean("show_app_camera", false)) items += btn("📷") { launch(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
        if (p.getBoolean("show_app_calc", false)) items += btn("🧮") { launch(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)) }
        items += btn("✕") { collapse() }

        leftRow.removeAllViews(); rightRow.removeAllViews()
        val mid = items.size / 2
        items.forEachIndexed { i, v -> if (i < mid) leftRow.addView(v) else rightRow.addView(v) }
        controlsWrapper.visibility = View.VISIBLE
        leftScroll.post { leftScroll.fullScroll(View.FOCUS_RIGHT) }
        rightScroll.post { rightScroll.scrollTo(0, 0) }
        toPill(ringColor); autoCollapse(7000)
    }

    private fun launch(i: Intent) { try { i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(i); collapse() } catch (_: Exception) {} }
    private fun arrowBtn(t: String, f: () -> Unit) = TextView(this).apply { text = t; textSize = 22f; setTextColor(Color.parseColor("#CCFFFFFF")); gravity = Gravity.CENTER; val p = (8 * resources.displayMetrics.density).toInt(); setPadding(p, 0, p, 0); setOnClickListener { f() } }
    private fun readout(t: String) = TextView(this).apply { text = t; setTextColor(Color.WHITE); textSize = 12f; gravity = Gravity.CENTER; val p = (7 * resources.displayMetrics.density).toInt(); setPadding(p, 0, p, 0) }
    private fun btn(t: String, f: () -> Unit) = TextView(this).apply { text = t; textSize = 17f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; val p = (8 * resources.displayMetrics.density).toInt(); setPadding(p, 0, p, 0); setOnClickListener { f(); autoCollapse(7000) } }

    private fun toPill(strokeColor: Int) {
        collapseTask?.let { handler.removeCallbacks(it) }; blinkTask?.let { handler.removeCallbacks(it) }; container.animate().cancel(); container.alpha = 1f
        val d = resources.displayMetrics.density; val sw = params.width; val sh = params.height
        bg.shape = GradientDrawable.RECTANGLE; bg.cornerRadius = 100f * d; bg.setColor(Color.BLACK); bg.setStroke((1 * d).toInt(), strokeColor)
        expanded = true
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260; interpolator = OvershootInterpolator(0.85f)
            addUpdateListener { a -> val f = a.animatedValue as Float; params.width = (sw + (expW - sw) * f).toInt(); params.height = (sh + (expH - sh) * f).toInt(); params.y = (camY - params.height / 2).coerceAtLeast(0); wm.updateViewLayout(container, params) }; start()
        }
    }

    private fun collapse() {
        collapseTask?.let { handler.removeCallbacks(it) }
        val sw = params.width; val sh = params.height; controlsWrapper.visibility = View.GONE; bannerWrapper.visibility = View.GONE; expanded = false
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 220
            addUpdateListener { a -> val f = a.animatedValue as Float; params.width = (sw + (ringSize - sw) * f).toInt(); params.height = (sh + (ringSize - sh) * f).toInt(); params.y = (camY - params.height / 2).coerceAtLeast(0); wm.updateViewLayout(container, params); if (f >= 1f) { bg.shape = GradientDrawable.OVAL; bg.setColor(Color.TRANSPARENT); bg.setStroke(stroke, ringColor) } }; start()
        }
    }

    private fun autoCollapse(ms: Long) { collapseTask?.let { handler.removeCallbacks(it) }; collapseTask = Runnable { if (expanded) collapse() }.also { handler.postDelayed(it, ms) } }
    private fun setIdleRing() { blinkTask?.let { handler.removeCallbacks(it) }; container.animate().cancel(); container.alpha = 1f; ringColor = Color.TRANSPARENT; if (!expanded) bg.setStroke(stroke, ringColor) }
    private fun startPulse() {
        blinkTask?.let { handler.removeCallbacks(it) }
        blinkTask = object : Runnable {
            override fun run() {
                if (!expanded) container.animate().alpha(1f).setDuration(250).withEndAction { container.animate().alpha(0.15f).setDuration(600).start() }.start()
                handler.postDelayed(this, 10_000L)
            }
        }.also { handler.post(it) }
    }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { super.onDestroy(); instance = null; blinkTask?.let { handler.removeCallbacks(it) }; collapseTask?.let { handler.removeCallbacks(it) }; if (::receiver.isInitialized) unregisterReceiver(receiver); if (::container.isInitialized) wm.removeView(container) }
}
